package com.example.khuraak

import com.example.khuraak.domain.Adaptive
import com.example.khuraak.domain.DayIntake
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.WeighIn
import com.example.khuraak.domain.WeeklyReports
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyReportTest {
    private val monday = LocalDate.of(2026, 10, 12)
    private val nextMonday = monday.plusWeeks(1)

    private fun days(vararg kp: Pair<Int, Int>) =
        kp.mapIndexed { i, (k, p) -> DayIntake(monday.plusDays(i.toLong()), k.toDouble(), p.toDouble()) }

    @Test fun weekStartIsMonday() {
        assertEquals(monday, WeeklyReports.weekStart(LocalDate.of(2026, 10, 18)))   // Sunday
        assertEquals(monday, WeeklyReports.lastWeekStart(nextMonday))
    }

    @Test fun countsOnlyFullyLoggedDays() {
        // 2000 target: the 600 kcal day is incomplete and ignored
        val r = WeeklyReports.build(monday, days(2000 to 110, 600 to 20, 2100 to 100), emptyList(), 2000, 112, Goal.CUT, nextMonday)
        assertEquals(7, r.daysElapsed)
        assertEquals(2, r.daysLogged)
        assertEquals(2050, r.avgKcal)
        assertEquals(2, r.daysOnCalories)
        assertEquals(1, r.daysOnProtein)
        assertEquals(monday, r.bestDay)
        assertTrue(r.tip.startsWith("Only 2 full days"))
    }

    @Test fun proteinTipWhenWellShort() {
        val r = WeeklyReports.build(monday, days(2000 to 70, 2000 to 75, 1950 to 72, 2050 to 70, 2000 to 73),
            emptyList(), 2000, 112, Goal.CUT, nextMonday)
        assertTrue(r.tip, r.tip.startsWith("Protein averaged 72 g"))
    }

    @Test fun weekendTip() {
        val r = WeeklyReports.build(monday,
            days(1900 to 110, 1950 to 110, 1900 to 110, 1950 to 110, 1900 to 110, 2600 to 110, 2500 to 110),
            emptyList(), 2000, 112, Goal.MAINTAIN, nextMonday)
        assertTrue(r.tip, r.tip.startsWith("Weekends ran about"))
    }

    @Test fun weightChangeAcrossWeek() {
        val w = (0..7).map { WeighIn(monday.minusDays(1).plusDays(it.toLong()), 70.0 - it * 0.1) }
        val r = WeeklyReports.build(monday, days(2000 to 110, 2000 to 110, 2000 to 110, 2000 to 110),
            Adaptive.trend(w), 2000, 112, Goal.CUT, nextMonday)
        assertTrue(r.weightChangeKg!! < 0)
    }

    @Test fun currentWeekSoFar() {
        val r = WeeklyReports.build(monday, days(2000 to 110), emptyList(), 2000, 112, Goal.CUT, monday.plusDays(2))
        assertEquals(3, r.daysElapsed)
        assertNull(r.weightChangeKg)
    }
}
