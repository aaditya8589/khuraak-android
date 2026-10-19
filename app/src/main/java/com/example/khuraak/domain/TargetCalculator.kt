package com.example.khuraak.domain

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Calorie and protein targets. Mirrors backend/app/calculations.py so the
 * app and the server always agree. Starting defaults: to be reviewed by a
 * registered dietitian before launch.
 */
object TargetCalculator {
    const val MIN_AGE = 18
    const val CUT_DEFICIT_KCAL = 500.0
    const val MAX_DEFICIT_FRACTION = 0.25
    const val BULK_SURPLUS_KCAL = 250.0
    const val PROTEIN_G_PER_KG = 1.6
    const val MIN_FAT_FRACTION = 0.20
    const val KCAL_PER_KG = 7700.0

    fun calorieFloor(sex: Sex): Int = if (sex == Sex.MALE) 1500 else 1200

    /** Mifflin-St Jeor basal metabolic rate, kcal/day. */
    fun bmr(weightKg: Double, heightCm: Double, age: Int, sex: Sex): Double {
        val s = if (sex == Sex.MALE) 5.0 else -161.0
        return 10 * weightKg + 6.25 * heightCm - 5 * age + s
    }

    fun compute(p: UserProfile): Targets {
        require(p.age >= MIN_AGE) { "Khuraak gives targets only to adults (18+)." }
        val bmr = bmr(p.weightKg, p.heightCm, p.age, p.sex)
        val maintenance = bmr * p.activity.factor

        var target = when (p.goal) {
            Goal.CUT -> maintenance - min(CUT_DEFICIT_KCAL, maintenance * MAX_DEFICIT_FRACTION)
            Goal.BULK -> maintenance + BULK_SURPLUS_KCAL
            Goal.MAINTAIN -> maintenance
        }
        val warnings = mutableListOf<String>()
        val floor = calorieFloor(p.sex)
        if (target < floor) {
            warnings += "Your target was raised to the safety minimum of $floor kcal. " +
                "Lose weight more slowly by staying active rather than eating less."
            target = floor.toDouble()
        }

        val calories = target.roundToInt()
        return Targets(
            bmr = bmr.roundToInt(),
            maintenanceKcal = maintenance.roundToInt(),
            calorieTarget = calories,
            proteinG = (p.weightKg * PROTEIN_G_PER_KG).roundToInt(),
            fatMinG = (calories * MIN_FAT_FRACTION / 9).roundToInt(),
            weeklyChangeKg = (target - maintenance) * 7 / KCAL_PER_KG,
            warnings = warnings,
        )
    }

    fun feetInchesToCm(feet: Int, inches: Int): Double = (feet * 12 + inches) * 2.54
}

data class Targets(
    val bmr: Int,
    val maintenanceKcal: Int,
    val calorieTarget: Int,
    val proteinG: Int,
    val fatMinG: Int,
    /** Expected weight change per week at this target; negative = loss. */
    val weeklyChangeKg: Double,
    val warnings: List<String>,
)
