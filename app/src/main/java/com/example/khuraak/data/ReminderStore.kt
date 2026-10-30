package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.ReminderKind
import com.example.khuraak.domain.ReminderSettings
import java.time.LocalTime

/** Reminder on/off and times, on the phone. */
class ReminderStore(context: Context) {
    private val prefs = context.getSharedPreferences("khuraak_reminders", Context.MODE_PRIVATE)

    fun load(): ReminderSettings = ReminderSettings(
        enabled = prefs.getBoolean("enabled", false),
        times = ReminderKind.entries.associateWith { k ->
            val default = ReminderSettings.DEFAULT_TIMES[k]
            when (val m = prefs.getInt("t_${k.name}", DEFAULT)) {
                DEFAULT -> default
                OFF -> null
                else -> LocalTime.of(m / 60, m % 60)
            }
        },
    )

    fun save(s: ReminderSettings) {
        val e = prefs.edit().putBoolean("enabled", s.enabled).putBoolean("configured", true)
        ReminderKind.entries.forEach { k ->
            e.putInt("t_${k.name}", s.time(k)?.let { it.hour * 60 + it.minute } ?: OFF)
        }
        e.apply()
    }

    /** True once the user has opened reminder settings or dismissed the Today card. */
    fun configured(): Boolean = prefs.getBoolean("configured", false)

    fun dismissCard() = prefs.edit().putBoolean("configured", true).apply()

    private companion object {
        const val DEFAULT = -2
        const val OFF = -1
    }
}
