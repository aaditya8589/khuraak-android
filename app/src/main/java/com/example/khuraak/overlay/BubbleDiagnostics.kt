package com.example.khuraak.overlay

import android.content.Context

/**
 * What the cart bubble last saw, so a "Copy report" in Khuraak can show why it didn't appear.
 * Stays on the phone; the user decides whether to share the report.
 */
object BubbleDiagnostics {
    private fun prefs(c: Context) = c.getSharedPreferences("khuraak_overlay_diag", Context.MODE_PRIVATE)

    fun event(c: Context, pkg: String) {
        prefs(c).edit().putString("event_pkg", pkg).putLong("event_at", System.currentTimeMillis()).apply()
    }

    fun connected(c: Context) = prefs(c).edit().putLong("connected_at", System.currentTimeMillis()).apply()

    fun scan(c: Context, summary: String, sample: String) {
        prefs(c).edit().putString("scan", summary).putString("sample", sample)
            .putLong("scan_at", System.currentTimeMillis()).remove("error").apply()
    }

    fun error(c: Context, e: Throwable) {
        prefs(c).edit().putString("error", "${e.javaClass.simpleName}: ${e.message}\n" +
            e.stackTrace.take(6).joinToString("\n") { "  at $it" }).apply()
    }

    fun report(c: Context, consent: Boolean, enabled: Boolean): String {
        val p = prefs(c)
        fun ago(key: String): String {
            val t = p.getLong(key, 0L)
            return if (t == 0L) "never" else "${(System.currentTimeMillis() - t) / 1000} s ago"
        }
        return buildString {
            appendLine("Khuraak cart bubble report")
            appendLine("consent: $consent, service on: $enabled")
            appendLine("service connected: ${ago("connected_at")}")
            appendLine("last event: ${ago("event_at")} from ${p.getString("event_pkg", "-")}")
            appendLine("last scan: ${ago("scan_at")}: ${p.getString("scan", "-")}")
            p.getString("error", null)?.let { appendLine("error: $it") }
            appendLine("--- screen text (T = text, D = description) ---")
            append(p.getString("sample", "-"))
        }
    }
}
