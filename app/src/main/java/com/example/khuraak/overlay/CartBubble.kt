package com.example.khuraak.overlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.khuraak.domain.CartScore
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The floating score bubble and its panel, drawn as an accessibility overlay (so no separate
 * "display over other apps" permission). Plain Android views keep it light.
 */
class CartBubble(private val service: AccessibilityService) {
    private val wm: WindowManager = requireNotNull(service.getSystemService(WindowManager::class.java))
    private val dp = service.resources.displayMetrics.density
    private val screenW = service.resources.displayMetrics.widthPixels
    private val screenH = service.resources.displayMetrics.heightPixels

    private var bubble: TextView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var score: CartScore? = null
    private var first: Int? = null
    private var count = 0
    private var names: List<String> = emptyList()
    private var todayTips: List<String> = emptyList()

    val isShowing: Boolean get() = bubble != null

    fun show(score: CartScore?, first: Int?, count: Int, names: List<String> = emptyList(), today: List<String> = emptyList()) {
        this.score = score; this.first = first; this.count = count; this.names = names; this.todayTips = today
        if (bubble == null) addBubble()
        styleBubble()
        if (panel != null) { removePanel(); addPanel() }   // refresh open panel with the new numbers
    }

    fun hide() {
        removePanel()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
    }

    private fun px(v: Int) = (v * dp).roundToInt()

    private fun color(s: CartScore?) = when {
        s == null -> SAFFRON
        s.score >= 70 -> GREEN
        s.score >= 50 -> HALDI
        else -> RED
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        val v = TextView(service).apply {
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            textSize = 18f
            contentDescription = "Khuraak cart score"
        }
        val lp = overlayParams(px(60), px(60)).apply {
            gravity = Gravity.TOP or Gravity.END
            x = px(10); y = (screenH * 0.38).roundToInt()
        }
        var downY = 0f; var startY = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { downY = e.rawY; startY = lp.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (e.rawY - downY).roundToInt()
                    if (abs(dy) > px(8)) moved = true
                    if (moved) { lp.y = (startY + dy).coerceIn(px(40), screenH - px(140)); wm.updateViewLayout(v, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) togglePanel(); true }
                else -> false
            }
        }
        wm.addView(v, lp)
        bubble = v; bubbleParams = lp
    }

    private fun styleBubble() {
        val v = bubble ?: return
        val s = score
        v.text = s?.score?.toString() ?: "–"
        v.setTextColor(if (s != null && s.score in 50..69) INK else Color.WHITE)
        v.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color(s))
            setStroke(px(2), Color.WHITE)
        }
        v.elevation = px(6).toFloat()
    }

    private fun togglePanel() = if (panel != null) removePanel() else addPanel()

    private fun addPanel() {
        val s = score
        val body = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(18), px(16), px(18), px(16))
        }
        fun text(t: String, size: Float, color: Int = INK_LIGHT, bold: Boolean = false, top: Int = 6) =
            TextView(service).apply {
                text = t; textSize = size; setTextColor(color)
                if (bold) setTypeface(typeface, Typeface.BOLD)
                setPadding(0, px(top), 0, 0)
            }.also { body.addView(it) }

        val header = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(service).apply {
            text = "Khuraak cart check"; textSize = 15f; setTextColor(SAFFRON_LIGHT); setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(TextView(service).apply {
            text = "✕"; textSize = 18f; setTextColor(INK_LIGHT); setPadding(px(12), px(4), px(4), px(4))
            setOnClickListener { removePanel() }
        })
        body.addView(header)

        if (s == null) {
            text("Add a few more items to get a score. Oil, atta, rice, sugar and masala aren't scored.", 14f, top = 10)
        } else {
            text("${s.score} / 100 · ${s.grade}", 22f, color(s), bold = true, top = 10)
            first?.let { f ->
                val d = s.score - f
                if (d != 0) text(if (d > 0) "▲ $d since you opened the cart" else "▼ ${-d} since you opened the cart", 13f,
                    if (d > 0) GREEN_LIGHT else RED_LIGHT)
            }
            text(s.headline, 15f, top = 8)
            if (todayTips.isNotEmpty()) {
                text("For today", 15f, SAFFRON_LIGHT, bold = true, top = 14)
                todayTips.forEach { text("• $it", 14f) }
            }
            text("Protein ${s.proteinG} g · about ${"%.1f".format(s.proteinDays)} days of your target · $count items read",
                13f, INK_DIM)
            if (s.swaps.isNotEmpty()) {
                text("Swaps that help most", 15f, SAFFRON_LIGHT, bold = true, top = 14)
                s.swaps.forEach { text("• ${it.text}", 14f) }
            }
            if (s.adds.isNotEmpty()) {
                text("Add for protein", 15f, SAFFRON_LIGHT, bold = true, top = 14)
                s.adds.forEach { text("• $it", 14f) }
            }
        }
        if (names.isNotEmpty()) {
            text("Read from your cart", 13f, SAFFRON_LIGHT, bold = true, top = 14)
            text(names.joinToString("\n") { "• $it" }, 13f, INK_DIM, top = 2)
            text("Something missing? Scroll the cart so it's on screen, or add it in Khuraak's Cart.", 12f, INK_DIM, top = 4)
        }
        text("Make changes in the app; this updates by itself. Values are typical for each kind of food; " +
            "scan or correct items in Khuraak for exact label numbers.", 12f, INK_DIM, top = 14)

        val scroll = ScrollView(service).apply {
            addView(body)
            background = GradientDrawable().apply { cornerRadius = px(20).toFloat(); setColor(CARD) }
            elevation = px(10).toFloat()
        }
        val width = minOf(screenW - px(32), px(380))
        val lp = overlayParams(width, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = px(110)                                       // above the app's pay button
            flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        // Keep the panel to about half the screen; it scrolls inside.
        scroll.layoutParams = android.view.ViewGroup.LayoutParams(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        scroll.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) { removePanel(); true } else false }
        body.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        lp.height = minOf(body.measuredHeight, (screenH * 0.55).roundToInt())
        wm.addView(scroll, lp)
        panel = scroll
    }

    private fun removePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
    }

    private fun overlayParams(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    )

    private companion object {
        // Khuraak theme colours (ui/theme/Color.kt)
        val SAFFRON = Color.parseColor("#A84D09")
        val SAFFRON_LIGHT = Color.parseColor("#F6A35B")
        val HALDI = Color.parseColor("#F2B705")
        val GREEN = Color.parseColor("#2F6B3B")
        val GREEN_LIGHT = Color.parseColor("#8CC79A")
        val RED = Color.parseColor("#9A3412")
        val RED_LIGHT = Color.parseColor("#F59E7A")
        val CARD = Color.parseColor("#2A231C")
        val INK = Color.parseColor("#231C15")
        val INK_LIGHT = Color.parseColor("#F1E9DF")
        val INK_DIM = Color.parseColor("#B8AC9E")
    }
}
