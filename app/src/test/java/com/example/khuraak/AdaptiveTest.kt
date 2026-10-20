package com.example.khuraak

import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.Adaptive
import com.example.khuraak.domain.DayIntake
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.Suggestion
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.domain.WeighIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AdaptiveTest {
    private val today = LocalDate.of(2026, 11, 10)

    /** Daily weigh-ins over [days], changing by [perDay] kg, plus a little noise. */
    private fun weights(start: Double, perDay: Double, days: Int) = (0 until days).map { i ->
        WeighIn(today.minusDays((days - 1 - i).toLong()), start + perDay * i + if (i % 2 == 0) 0.3 else -0.3)
    }

    private fun intake(kcal: Double, days: Int) =
        (0 until days).map { DayIntake(today.minusDays(it.toLong()), kcal, 100.0) }

    @Test fun trendSmoothsNoise() {
        val t = Adaptive.trend(listOf(WeighIn(today.minusDays(2), 70.0), WeighIn(today.minusDays(1), 72.0),
            WeighIn(today, 70.0)))
        assertEquals(70.0, t[0].trendKg, 0.001)
        assertEquals(70.2, t[1].trendKg, 0.001)
        assertTrue(t[2].trendKg in 70.0..70.3)
    }

    @Test fun notEnoughData() {
        val s = Adaptive.suggestion(weights(70.0, 0.0, 5), intake(2000.0, 5), 2633, 2133, today)
        assertTrue(s is Suggestion.NotYet)
        assertTrue((s as Suggestion.NotYet).message.contains("more weigh-ins"))
    }

    @Test fun incompleteDaysDontCount() {
        // 20 days of only 600 kcal logged: below half the target, so treated as unlogged
        val s = Adaptive.suggestion(weights(70.0, 0.0, 20), intake(600.0, 20), 2633, 2133, today)
        assertTrue((s as Suggestion.NotYet).message.contains("fully logged days"))
    }

    @Test fun eatingTargetButNotLosingLowersMaintenance() {
        // Ate 2133 a day for 3 weeks, weight flat -> real maintenance is about 2133, not 2633
        val s = Adaptive.suggestion(weights(70.0, 0.0, 21), intake(2133.0, 21), 2633, 2133, today)
        val u = s as Suggestion.Update
        assertTrue("got ${u.newKcal}", u.newKcal in 2500..2600)   // 20% of the way to the estimate
        assertTrue(u.estimateKcal in 2050..2300)
    }

    @Test fun bigGapIsCappedAt150() {
        // Ate only 1500 a day with weight flat: estimate ~1600, but one update moves at most 150 kcal
        val s = Adaptive.suggestion(weights(70.0, 0.0, 21), intake(1500.0, 21), 2633, 2133, today)
        assertEquals(2483, (s as Suggestion.Update).newKcal)
    }

    @Test fun losingAsPlannedIsOnTrack() {
        // 500 kcal/day deficit should lose about 0.065 kg/day
        val s = Adaptive.suggestion(weights(72.0, -500.0 / 7700, 21), intake(2133.0, 21), 2633, 2133, today)
        assertTrue("got $s", s is Suggestion.OnTrack)
    }

    @Test fun losingFasterThanPlannedRaisesMaintenance() {
        val s = Adaptive.suggestion(weights(72.0, -0.15, 21), intake(2133.0, 21), 2633, 2133, today)
        val u = s as Suggestion.Update
        assertTrue(u.newKcal > 2633)
    }

    @Test fun tooFastLossIsFlagged() {
        val t = Adaptive.trend(weights(80.0, -0.2, 21))      // ~1.4 kg a week at 80 kg
        assertTrue(Adaptive.losingTooFast(t, today))
        assertFalse(Adaptive.losingTooFast(Adaptive.trend(weights(80.0, -0.05, 21)), today))
    }

    @Test fun weeklyChangeOfSteadyLoss() {
        val t = Adaptive.trend(weights(80.0, -0.1, 28))
        assertEquals(-0.7, Adaptive.weeklyChangeKg(t, today)!!, 0.15)
    }

    @Test fun overrideReplacesFormulaMaintenance() {
        val p = UserProfile(Sex.MALE, 20, 175.0, 70.0, Activity.MODERATE, Goal.CUT, DietType.VEG, MealSource.HOME, null)
        val t = TargetCalculator.compute(p, maintenanceOverride = 2400)
        assertEquals(2400, t.maintenanceKcal)
        assertEquals(1900, t.calorieTarget)
    }
}
