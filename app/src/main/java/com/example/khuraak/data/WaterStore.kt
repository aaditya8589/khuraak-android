package com.example.khuraak.data

import android.content.Context
import java.time.LocalDate

/** Water drunk per day (ml), on the phone, plus which days still need uploading. */
class WaterStore(context: Context) {
    private val prefs = context.getSharedPreferences("khuraak_water", Context.MODE_PRIVATE)

    fun get(date: LocalDate): Int = prefs.getInt("d_$date", 0)

    /** The user's own daily goal, or null to use the suggested one. */
    fun customGoal(): Int? = prefs.getInt("goal_ml", 0).takeIf { it > 0 }

    fun setCustomGoal(ml: Int?) = prefs.edit().putInt("goal_ml", ml ?: 0).apply()

    fun set(date: LocalDate, ml: Int, markDirty: Boolean = true) {
        prefs.edit().putInt("d_$date", ml.coerceIn(0, 10000)).apply()
        if (markDirty) editDirty { it + date.toString() }
    }

    /** Last [days] days that have water logged, oldest first. */
    fun recent(today: LocalDate, days: Long): List<Pair<LocalDate, Int>> =
        (days - 1 downTo 0).map { today.minusDays(it) }.map { it to get(it) }.filter { it.second > 0 }

    fun dirtyDates(): Set<LocalDate> =
        prefs.getString("dirty", "")!!.split(",").filter { it.isNotBlank() }
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()

    fun clearDirty(d: LocalDate) = editDirty { it - d.toString() }

    private fun editDirty(change: (Set<String>) -> Set<String>) {
        synchronized(this) {
            val cur = prefs.getString("dirty", "")!!.split(",").filter { it.isNotBlank() }.toSet()
            prefs.edit().putString("dirty", change(cur).joinToString(",")).apply()
        }
    }
}
