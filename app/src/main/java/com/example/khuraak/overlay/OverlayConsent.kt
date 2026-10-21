package com.example.khuraak.overlay

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/**
 * The in-app cart bubble needs two things: the user's consent (given in Khuraak, after reading
 * what it does) and the accessibility service turned on in Android Settings.
 */
object OverlayConsent {
    /** Apps the cart bubble works in. Must match packageNames in res/xml/cart_watcher_config.xml. */
    val GROCERY_APPS = setOf(
        "com.zeptoconsumerapp",      // Zepto
        "com.grofers.customerapp",   // Blinkit
        "in.swiggy.android",         // Swiggy (Instamart)
    )

    private fun prefs(c: Context) = c.getSharedPreferences("khuraak_overlay", Context.MODE_PRIVATE)

    fun given(c: Context): Boolean = prefs(c).getBoolean("consent", false)

    fun setGiven(c: Context, value: Boolean) = prefs(c).edit().putBoolean("consent", value).apply()

    /** False in the "share" version, which leaves the service out (see app/build.gradle.kts). */
    fun available(c: Context): Boolean = try {
        c.packageManager.getServiceInfo(ComponentName(c, CartWatcherService::class.java), 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun serviceEnabled(c: Context): Boolean {
        val am = c.getSystemService(AccessibilityManager::class.java) ?: return false
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
            it.resolveInfo.serviceInfo.packageName == c.packageName &&
                it.resolveInfo.serviceInfo.name == CartWatcherService::class.java.name
        }
    }

    fun openSettings(c: Context) {
        c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
