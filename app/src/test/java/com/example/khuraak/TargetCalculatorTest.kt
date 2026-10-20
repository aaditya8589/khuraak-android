package com.example.khuraak

import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.Training
import com.example.khuraak.domain.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Same cases as backend/tests/test_calculations.py, so app and server agree. */
class TargetCalculatorTest {

    private fun profile(
        sex: Sex = Sex.MALE, age: Int = 20, height: Double = 175.0, weight: Double = 70.0,
        activity: Activity = Activity.MODERATE, goal: Goal = Goal.CUT,
    ) = UserProfile(sex, age, height, weight, activity, goal, DietType.VEG, MealSource.HOME, null)

    @Test fun bmrMale() =
        assertEquals(1698.75, TargetCalculator.bmr(70.0, 175.0, 20, Sex.MALE), 0.001)

    @Test fun bmrFemale() =
        assertEquals(1264.0, TargetCalculator.bmr(55.0, 160.0, 25, Sex.FEMALE), 0.001)

    @Test fun cutTargetsForTypicalGymStudent() {
        val t = TargetCalculator.compute(profile())
        assertEquals(1699, t.bmr)
        assertEquals(2633, t.maintenanceKcal)
        assertEquals(2133, t.calorieTarget)
        assertEquals(112, t.proteinG)
        assertEquals(47, t.fatMinG)
        assertTrue(t.warnings.isEmpty())
        assertEquals(-0.45, t.weeklyChangeKg, 0.01)
    }

    @Test fun bulkAddsLeanSurplus() {
        val t = TargetCalculator.compute(profile(goal = Goal.BULK))
        assertEquals(t.maintenanceKcal + 250, t.calorieTarget)
    }

    @Test fun smallPersonCutHitsFloorWithWarning() {
        val t = TargetCalculator.compute(
            profile(Sex.FEMALE, 30, 150.0, 45.0, Activity.SEDENTARY, Goal.CUT)
        )
        assertEquals(1200, t.calorieTarget)
        assertEquals(1, t.warnings.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun minorsRejected() {
        TargetCalculator.compute(profile(age = 16))
    }

    @Test fun feetInchesConversion() =
        assertEquals(175.26, TargetCalculator.feetInchesToCm(5, 9), 0.01)

    @Test fun workoutsAddAModestAmount() {
        // Desk student, 72 kg, lifts 4-6 days: 1718.75 x 1.2 + 5 x 3 x 72 / 7
        val p = profile(weight = 72.0, activity = Activity.SEDENTARY).copy(training = Training.REGULAR)
        val t = TargetCalculator.compute(p)
        assertEquals(154, t.trainingKcal)
        assertEquals(2217, t.maintenanceKcal)
    }

    @Test fun noWorkoutsAddsNothing() {
        // 72 kg, 176 cm, 20: BMR 1725 x 1.2
        val t = TargetCalculator.compute(profile(weight = 72.0, height = 176.0, activity = Activity.SEDENTARY))
        assertEquals(0, t.trainingKcal)
        assertEquals(2070, t.maintenanceKcal)
    }

    @Test fun oldVeryActiveReadsAsOnFeetMostOfDay() {
        assertEquals(Activity.MODERATE, Activity.parse("very_active"))
        assertEquals(Activity.LIGHT, Activity.parse("light"))
        assertEquals(Training.NONE, Training.parse(null))
    }
}
