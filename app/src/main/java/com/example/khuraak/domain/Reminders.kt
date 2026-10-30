package com.example.khuraak.domain

import java.time.LocalDateTime
import java.time.LocalTime

enum class ReminderKind(val label: String, val slot: MealSlot?) {
    WEIGH_IN("Morning weigh-in", null),
    BREAKFAST("Breakfast", MealSlot.BREAKFAST),
    LUNCH("Lunch", MealSlot.LUNCH),
    DINNER("Dinner", MealSlot.DINNER),
    /** Off by default; for creatine and other daily supplements not ticked yet. */
    SUPPLEMENTS("Supplements", null),
}

/** When to remind. A null time means that reminder is off. */
data class ReminderSettings(
    val enabled: Boolean = false,
    val times: Map<ReminderKind, LocalTime?> = DEFAULT_TIMES,
) {
    fun time(kind: ReminderKind): LocalTime? = times[kind]

    companion object {
        /** Time a reminder gets when the user switches it on. */
        fun suggested(kind: ReminderKind): LocalTime = DEFAULT_TIMES[kind] ?: LocalTime.of(21, 0)

        val DEFAULT_TIMES = mapOf(
            ReminderKind.WEIGH_IN to LocalTime.of(8, 0),
            ReminderKind.BREAKFAST to LocalTime.of(10, 0),
            ReminderKind.LUNCH to LocalTime.of(14, 30),
            ReminderKind.DINNER to LocalTime.of(21, 30),
        )
    }
}

object Reminders {
    /** The next reminder strictly after [now] (today or tomorrow), or null if all are off. */
    fun next(s: ReminderSettings, now: LocalDateTime): Pair<ReminderKind, LocalDateTime>? {
        if (!s.enabled) return null
        return ReminderKind.entries.mapNotNull { k ->
            s.time(k)?.let { t ->
                val today = now.toLocalDate().atTime(t)
                k to (if (today.isAfter(now)) today else today.plusDays(1))
            }
        }.minByOrNull { it.second }
    }

    /** Remind only when it's still needed: the meal isn't logged, or there's no weigh-in today. */
    fun shouldNotify(
        kind: ReminderKind,
        loggedSlots: Set<MealSlot>,
        weighedToday: Boolean,
        supplementsPending: List<String> = emptyList(),
    ): Boolean = when (kind) {
        ReminderKind.WEIGH_IN -> !weighedToday
        ReminderKind.SUPPLEMENTS -> supplementsPending.isNotEmpty()
        else -> kind.slot !in loggedSlots
    }

    fun title(kind: ReminderKind): String = when (kind) {
        ReminderKind.WEIGH_IN -> "Quick weigh-in?"
        ReminderKind.SUPPLEMENTS -> "Supplements today?"
        else -> "${kind.label} not logged yet"
    }

    fun body(kind: ReminderKind, pending: List<String> = emptyList()): String = when (kind) {
        ReminderKind.WEIGH_IN -> "Before breakfast is best. One number a day keeps your trend accurate."
        ReminderKind.SUPPLEMENTS -> "Not ticked yet: ${pending.joinToString(", ").ifEmpty { "your daily supplements" }}. " +
            "Tap to tick them and keep your streak."
        else -> "Tap to add it. Ate the same as yesterday? \"Same again\" is one tap."
    }
}
