package com.example.khuraak.domain

import kotlin.math.roundToInt

/**
 * Daily water goal: about 35 ml per kg of body weight, more for people who work out or are on their
 * feet all day, in whole 250 ml glasses. A general guide, not medical advice; food and other drinks
 * add water too.
 */
object Water {
    const val GLASS_ML = 250
    const val ML_PER_KG = 35.0
    const val MIN_GOAL_ML = 2000
    const val MAX_GOAL_ML = 4500

    fun goalMl(p: UserProfile): Int {
        val base = p.weightKg * ML_PER_KG
        val workouts = when (p.training) {
            Training.NONE -> 0
            Training.SOME -> 350
            Training.REGULAR -> 500
        }
        val onFeet = if (p.activity == Activity.MODERATE) 250 else 0
        val glasses = ((base + workouts + onFeet) / GLASS_ML).roundToInt()
        return (glasses * GLASS_ML).coerceIn(MIN_GOAL_ML, MAX_GOAL_ML)
    }

    fun glasses(ml: Int): Int = ml / GLASS_ML

    /** Range for a goal the user sets themselves. */
    const val MIN_CUSTOM_ML = 1000
    const val MAX_CUSTOM_ML = 6000

    /** "1.25 L" / "750 ml". */
    fun format(ml: Int): String = if (ml >= 1000) {
        val l = ml / 1000.0
        (if (ml % 1000 == 0) "${l.toInt()}" else "%.2f".format(l).trimEnd('0').trimEnd('.')) + " L"
    } else "$ml ml"
}
