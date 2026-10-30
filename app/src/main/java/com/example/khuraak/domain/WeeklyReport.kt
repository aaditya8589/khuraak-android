package com.example.khuraak.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** Summary of one Monday-to-Sunday week. */
data class WeekReport(
    val weekStart: LocalDate,
    /** Days in the week that are over (7 for a past week, fewer for the current one). */
    val daysElapsed: Int,
    val daysLogged: Int,
    val avgKcal: Int?,
    val avgProteinG: Int?,
    /** Logged days within ±10% of the calorie target. */
    val daysOnCalories: Int,
    /** Logged days reaching at least 90% of the protein target. */
    val daysOnProtein: Int,
    /** Change in trend weight across the week (negative = lost), when there are weigh-ins. */
    val weightChangeKg: Double?,
    val bestDay: LocalDate?,
    val tip: String,
    /** Daily supplements: name to days taken this week. */
    val supplements: List<Pair<String, Int>> = emptyList(),
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
}

object WeeklyReports {
    const val CALORIE_BAND = 0.10
    const val PROTEIN_HIT = 0.90
    const val MIN_LOGGED_DAYS = 4

    fun weekStart(d: LocalDate): LocalDate = d.with(DayOfWeek.MONDAY)

    /** Monday of the last fully finished week. */
    fun lastWeekStart(today: LocalDate): LocalDate = weekStart(today).minusWeeks(1)

    fun build(
        weekStart: LocalDate,
        intakes: List<DayIntake>,
        trend: List<TrendPoint>,
        calorieTarget: Int,
        proteinTarget: Int,
        goal: Goal,
        today: LocalDate,
    ): WeekReport {
        val end = weekStart.plusDays(6)
        val elapsed = when {
            today.isAfter(end) -> 7
            today.isBefore(weekStart) -> 0
            else -> (today.toEpochDay() - weekStart.toEpochDay() + 1).toInt()
        }
        // A day "counts" only when it looks fully logged (half the target or more), same rule as the check-in.
        val days = intakes.filter { !it.date.isBefore(weekStart) && !it.date.isAfter(end) }
            .filter { it.kcal >= Adaptive.COMPLETE_DAY_FRACTION * calorieTarget }
        val onCal = days.count { abs(it.kcal - calorieTarget) <= CALORIE_BAND * calorieTarget }
        val onProtein = days.count { it.proteinG >= PROTEIN_HIT * proteinTarget }
        val avgKcal = days.takeIf { it.isNotEmpty() }?.map { it.kcal }?.average()
        val avgProtein = days.takeIf { it.isNotEmpty() }?.map { it.proteinG }?.average()

        val week = trend.filter { !it.date.isBefore(weekStart.minusDays(1)) && !it.date.isAfter(end) }
        val change = if (week.size >= 2) week.last().trendKg - week.first().trendKg else null

        // Best day: hits protein and closest to the calorie target.
        val best = days.sortedWith(compareBy<DayIntake>({ it.proteinG < PROTEIN_HIT * proteinTarget },
            { abs(it.kcal - calorieTarget) })).firstOrNull()?.date

        val tip = tip(days, avgKcal, avgProtein, change, calorieTarget, proteinTarget, goal, trend, end)
        return WeekReport(weekStart, elapsed, days.size, avgKcal?.roundToInt(), avgProtein?.roundToInt(),
            onCal, onProtein, change, best, tip)
    }

    private fun tip(
        days: List<DayIntake>, avgKcal: Double?, avgProtein: Double?, change: Double?,
        calorieTarget: Int, proteinTarget: Int, goal: Goal, trend: List<TrendPoint>, end: LocalDate,
    ): String {
        if (days.size < MIN_LOGGED_DAYS) {
            return "Only ${days.size} full day${if (days.size == 1) "" else "s"} logged. Aim for $MIN_LOGGED_DAYS or more " +
                "next week; \"Same again\" and My meals make repeat meals one tap."
        }
        if (Adaptive.losingTooFast(trend, end)) {
            return "Your weight dropped faster than 1% a week. Add a small snack (curd, chana or a glass of milk) " +
                "to protect muscle."
        }
        val proteinShort = proteinTarget - (avgProtein ?: 0.0)
        if (proteinShort > 0.2 * proteinTarget) {
            return "Protein averaged ${avgProtein!!.roundToInt()} g, about ${proteinShort.roundToInt()} g short a day. " +
                "One extra katori of curd, dal or a paneer or egg dish at lunch closes most of that gap."
        }
        val weekend = days.filter { it.date.dayOfWeek == DayOfWeek.SATURDAY || it.date.dayOfWeek == DayOfWeek.SUNDAY }
        val weekday = days - weekend.toSet()
        if (weekend.isNotEmpty() && weekday.isNotEmpty()) {
            val gap = weekend.map { it.kcal }.average() - weekday.map { it.kcal }.average()
            if (gap > 300) {
                return "Weekends ran about ${gap.roundToInt()} kcal higher than weekdays. " +
                    "Planning one lighter meal on Saturday and Sunday keeps the week on track."
            }
        }
        val over = (avgKcal ?: 0.0) - calorieTarget
        when (goal) {
            Goal.CUT -> if (over > 0.1 * calorieTarget) {
                return "You averaged about ${over.roundToInt()} kcal over your target. Watch oil and sweets: " +
                    "choosing \"light\" oil on two dishes a day saves roughly 100 to 150 kcal."
            } else if (change != null && change >= 0) {
                return "Calories were on target but your trend didn't drop this week. That's normal for a week or two; " +
                    "keep going and the check-in will adjust your maintenance if it continues."
            }
            Goal.BULK -> if (over < -0.1 * calorieTarget) {
                return "You averaged about ${(-over).roundToInt()} kcal under your target. An extra roti with ghee, " +
                    "a banana shake or a handful of peanuts makes the surplus easy."
            }
            Goal.MAINTAIN -> {}
        }
        return "Solid week: ${days.size} days logged, protein on track on ${days.count { it.proteinG >= PROTEIN_HIT * proteinTarget }}. " +
            "Keep the same routine."
    }
}
