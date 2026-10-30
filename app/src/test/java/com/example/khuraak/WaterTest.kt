package com.example.khuraak

import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.Training
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.domain.Water
import org.junit.Assert.assertEquals
import org.junit.Test

class WaterTest {
    private fun p(kg: Double, training: Training = Training.NONE, activity: Activity = Activity.SEDENTARY) =
        UserProfile(Sex.MALE, 21, 175.0, kg, activity, Goal.CUT, DietType.VEG, MealSource.HOME, null, training)

    @Test fun goalFromWeightInGlasses() {
        assertEquals(2500, Water.goalMl(p(72.0)))                         // 2520 -> 10 glasses
        assertEquals(3000, Water.goalMl(p(72.0, Training.REGULAR)))       // 3020 -> 12 glasses
        assertEquals(3250, Water.goalMl(p(72.0, Training.REGULAR, Activity.MODERATE)))
    }

    @Test fun goalStaysInSensibleRange() {
        assertEquals(2000, Water.goalMl(p(45.0)))
        assertEquals(4500, Water.goalMl(p(150.0, Training.REGULAR)))
    }

    @Test fun formatting() {
        assertEquals("750 ml", Water.format(750))
        assertEquals("1.25 L", Water.format(1250))
        assertEquals("3 L", Water.format(3000))
        assertEquals("2.5 L", Water.format(2500))
        assertEquals(5, Water.glasses(1300))
    }
}
