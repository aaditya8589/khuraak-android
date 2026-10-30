package com.example.khuraak.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.khuraak.data.ProfileStore
import com.example.khuraak.domain.CartReader
import com.example.khuraak.domain.CartScorer
import com.example.khuraak.domain.CartSession
import com.example.khuraak.domain.OcrLine
import com.example.khuraak.domain.TargetCalculator
import java.util.UUID
import kotlin.math.roundToInt
import java.time.LocalDate
import com.example.khuraak.data.LogStore
import com.example.khuraak.domain.CartToday
import com.example.khuraak.domain.TodayStatus

/**
 * Reads the cart screen of Zepto, Blinkit and Instamart and shows the Khuraak score bubble.
 * Read-only: it never clicks, types or changes anything in those apps. Nothing leaves the phone.
 */
class CartWatcherService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val session = CartSession()
    private var bubble: CartBubble? = null
    private var currentApp: String? = null
    private var lastCartSeen = 0L
    private var firstScore: Int? = null

    /**
     * Grocery apps change their screen constantly (banners, timers), so scans are throttled, not
     * debounced: at most one scan per SCAN_DELAY_MS, and one always runs after a change.
     */
    private var scanQueued = false
    private val scan = Runnable { scanQueued = false; scanNow() }

    /**
     * While the bubble shows, hide it once the user leaves the grocery app. Android doesn't tell this
     * service which other app is open (it only watches grocery apps), so "unknown" twice in a row
     * counts as gone; coming back to the app shows the bubble again.
     */
    private var misses = 0
    private val watchLeave = object : Runnable {
        override fun run() {
            val pkg = rootInActiveWindow?.packageName?.toString()
            when {
                pkg in OverlayConsent.GROCERY_APPS -> misses = 0
                pkg != null -> misses = LEAVE_MISSES
                else -> misses++
            }
            if (misses >= LEAVE_MISSES) {
                misses = 0
                bubble?.hide()
            } else if (bubble?.isShowing == true) {
                handler.postDelayed(this, LEAVE_CHECK_MS)
            }
        }
    }

    override fun onServiceConnected() {
        BubbleDiagnostics.connected(this)
        bubble = try { CartBubble(this) } catch (e: Exception) { BubbleDiagnostics.error(this, e); null }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        BubbleDiagnostics.event(this, pkg)
        if (pkg !in OverlayConsent.GROCERY_APPS || !OverlayConsent.given(this)) return
        if (!scanQueued) {
            scanQueued = true
            handler.postDelayed(scan, SCAN_DELAY_MS)
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        bubble?.hide()
        super.onDestroy()
    }

    private fun scanNow() {
        try {
            scanOrThrow()
        } catch (e: Exception) {
            BubbleDiagnostics.error(this, e)   // never crash the service; the report shows what went wrong
        }
    }

    private fun scanOrThrow() {
        val root = rootInActiveWindow ?: run { BubbleDiagnostics.scan(this, "no active window", "-"); return }
        val pkg = root.packageName?.toString() ?: return
        if (pkg !in OverlayConsent.GROCERY_APPS) { bubble?.hide(); return }

        val lines = ArrayList<OcrLine>()
        collect(root, lines, 0)
        val sample = lines.take(80).joinToString("\n") { "${it.text.take(70)} @${it.left},${it.top},${it.right},${it.bottom}" }
        if (!looksLikeCart(lines)) {
            BubbleDiagnostics.scan(this, "$pkg: ${lines.size} texts, not a cart screen", sample)
            bubble?.hide(); return
        }

        val now = SystemClock.elapsedRealtime()
        if (pkg != currentApp || now - lastCartSeen > SESSION_GAP_MS) {
            session.clear(); firstScore = null; currentApp = pkg
        }
        lastCartSeen = now

        // Only rows with a − n + quantity control are cart items; suggestions ("You might also like") have none.
        val (visible, _) = CartReader.fromScreenshot(lines, requireStepper = true) { UUID.randomUUID().toString() }
        session.update(visible)
        val items = session.items
        BubbleDiagnostics.scan(this, "$pkg: ${lines.size} texts, cart screen, ${visible.size} rows read, " +
            "${items.size} in session: ${items.joinToString { "${it.name.take(30)} x${it.count}" }}", sample)
        if (items.isEmpty()) { bubble?.hide(); return }

        val store = ProfileStore(this)
        val profile = store.load() ?: run { bubble?.hide(); return }
        val targets = TargetCalculator.compute(profile, store.maintenanceOverride())
        val score = CartScorer.score(items, targets, profile.goal, profile.diet)
        if (firstScore == null && score != null) firstScore = score.score
        // What's been eaten today, so the bubble can say what this cart means for today.
        val eaten = LogStore(this).load(LocalDate.now())
        val today = TodayStatus(
            kcalLeft = targets.calorieTarget - eaten.sumOf { it.nutrients.kcal }.roundToInt(),
            proteinLeft = targets.proteinG - eaten.sumOf { it.nutrients.proteinG }.roundToInt(),
            calorieTarget = targets.calorieTarget,
        )
        bubble?.show(score, firstScore, items.size,
            items.map { "${it.name.take(40)} · ${it.packG.roundToInt()} g × ${it.count}" },
            CartToday.tips(items, today, profile.diet))
        misses = 0
        handler.removeCallbacks(watchLeave)
        handler.postDelayed(watchLeave, LEAVE_CHECK_MS)
    }

    /** Text nodes on screen, with their positions, in the same shape as text read from a screenshot. */
    private fun collect(node: AccessibilityNodeInfo?, out: MutableList<OcrLine>, depth: Int) {
        if (node == null || depth > 40 || out.size > 600) return
        // Text, or a description when there's no text (some apps put a row's words in its description).
        val text = (node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: node.contentDescription?.toString()?.trim())
        if (!text.isNullOrEmpty() && node.isVisibleToUser) {
            val r = Rect()
            node.getBoundsInScreen(r)
            if (r.width() > 0 && r.height() > 0) {
                // One node can hold a wrapped name ("Milk UHT\n(Pouch Brik)"): keep it as one line.
                out += OcrLine(text.replace('\n', ' '), r.left, r.top, r.right, r.bottom)
            }
        }
        for (i in 0 until node.childCount) collect(node.getChild(i), out, depth + 1)
    }

    private fun looksLikeCart(lines: List<OcrLine>): Boolean {
        val all = lines.joinToString(" ") { it.text.lowercase() }
        return CART_MARKERS.any { all.contains(it) }
    }

    companion object {
        const val SCAN_DELAY_MS = 450L
        const val LEAVE_CHECK_MS = 700L
        const val LEAVE_MISSES = 2
        /** Coming back to the cart after this long starts a new check. */
        const val SESSION_GAP_MS = 120_000L
        val CART_MARKERS = listOf("to pay", "bill details", "bill summary", "item total", "items total", "grand total",
            "place order", "proceed to pay", "select delivery", "proceed to checkout", "your cart", "my cart",
            "review cart", "click to pay", "slide to pay")
    }
}
