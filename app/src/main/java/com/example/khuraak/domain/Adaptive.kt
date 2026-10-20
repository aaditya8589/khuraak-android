package com.example.khuraak.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

data class WeighIn(val date: LocalDate, val kg: Double)

/** A weigh-in with its smoothed trend value. */
data class TrendPoint(val date: LocalDate, val kg: Double, val trendKg: Double)

/** What one day's food log adds up to. */
data class DayIntake(val date: LocalDate, val kcal: Double, val proteinG: Double)

sealed interface Suggestion {
    /** Not enough data yet; [message] says what's missing. */
    data class NotYet(val message: String) : Suggestion

    /** Estimate matches the current maintenance closely; nothing to change. */
    data class OnTrack(val estimateKcal: Int, val message: String) : Suggestion

    /** Offer to move maintenance from [currentKcal] to [newKcal]. */
    data class Update(val currentKcal: Int, val newKcal: Int, val estimateKcal: Int, val message: String) : Suggestion
}

/**
 * Learns a user's real maintenance from their weight trend and food log.
 * Mirrors backend/app/calculations.py: EMA trend (alpha 0.1), energy balance
 * (7700 kcal per kg), 80/20 blend with the current value, max 150 kcal change.
 */
object Adaptive {
    const val ALPHA = 0.1
    const val KCAL_PER_KG = 7700.0
    const val BLEND_NEW = 0.2
    const val MAX_CHANGE = 150
    const val WINDOW_DAYS = 21L
    const val MIN_SPAN_DAYS = 14L
    const val MIN_WEIGH_INS = 6
    const val MIN_LOGGED_DAYS = 10
    /** A day counts as fully logged when it reaches half the calorie target. */
    const val COMPLETE_DAY_FRACTION = 0.5

    /** Exponential moving average over weigh-ins, oldest first. */
    fun trend(weighIns: List<WeighIn>): List<TrendPoint> {
        val sorted = weighIns.sortedBy { it.date }
        var t: Double? = null
        return sorted.map { w ->
            val prev = t
            val next = if (prev == null) w.kg else prev + ALPHA * (w.kg - prev)
            t = next
            TrendPoint(w.date, w.kg, next)
        }
    }

    /** Trend change per week over the last [days] days (negative = losing). */
    fun weeklyChangeKg(points: List<TrendPoint>, today: LocalDate, days: Long = 14): Double? {
        val recent = points.filter { !it.date.isBefore(today.minusDays(days)) }
        if (recent.size < 2) return null
        val span = ChronoUnit.DAYS.between(recent.first().date, recent.last().date)
        if (span < 6) return null
        return (recent.last().trendKg - recent.first().trendKg) / span * 7
    }

    /** True when the trend falls faster than 1% of body weight per week. */
    fun losingTooFast(points: List<TrendPoint>, today: LocalDate): Boolean {
        val weekly = weeklyChangeKg(points, today) ?: return false
        val weight = points.lastOrNull()?.trendKg ?: return false
        return weekly < 0 && -weekly / weight > 0.01
    }

    fun suggestion(
        weighIns: List<WeighIn>,
        intakes: List<DayIntake>,
        currentMaintenance: Int,
        calorieTarget: Int,
        today: LocalDate,
    ): Suggestion {
        val from = today.minusDays(WINDOW_DAYS)
        val points = trend(weighIns).filter { !it.date.isBefore(from) }
        val complete = intakes.filter { !it.date.isBefore(from) && it.kcal >= COMPLETE_DAY_FRACTION * calorieTarget }

        val span = if (points.size >= 2) ChronoUnit.DAYS.between(points.first().date, points.last().date) else 0
        val needs = buildList {
            if (points.size < MIN_WEIGH_INS) add("${MIN_WEIGH_INS - points.size} more weigh-ins")
            if (span < MIN_SPAN_DAYS) add("${MIN_SPAN_DAYS - span} more days of weigh-ins")
            if (complete.size < MIN_LOGGED_DAYS) add("${MIN_LOGGED_DAYS - complete.size} more fully logged days")
        }
        if (needs.isNotEmpty()) {
            return Suggestion.NotYet("To learn your real maintenance, Khuraak needs ${needs.joinToString(", ")}.")
        }

        val avgIntake = complete.map { it.kcal }.average()
        val change = points.last().trendKg - points.first().trendKg
        val estimate = avgIntake - change * KCAL_PER_KG / span
        val blended = (1 - BLEND_NEW) * currentMaintenance + BLEND_NEW * estimate
        val step = (blended - currentMaintenance).coerceIn(-MAX_CHANGE.toDouble(), MAX_CHANGE.toDouble())
        val newKcal = (currentMaintenance + step).roundToInt()
        val weekly = change / span * 7
        val trendText = when {
            abs(weekly) < 0.05 -> "your weight has been steady"
            weekly < 0 -> "you've lost about ${"%.1f".format(-weekly)} kg a week"
            else -> "you've gained about ${"%.1f".format(weekly)} kg a week"
        }
        val basis = "You ate about ${avgIntake.roundToInt()} kcal a day and $trendText, " +
            "so your real maintenance looks like about ${estimate.roundToInt()} kcal."

        return if (abs(newKcal - currentMaintenance) < 50) {
            Suggestion.OnTrack(estimate.roundToInt(), "$basis Your targets are about right.")
        } else {
            Suggestion.Update(currentMaintenance, newKcal, estimate.roundToInt(),
                "$basis Khuraak moves your maintenance gradually, at most $MAX_CHANGE kcal at a time.")
        }
    }
}
