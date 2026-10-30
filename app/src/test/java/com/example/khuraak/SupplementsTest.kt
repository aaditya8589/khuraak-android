package com.example.khuraak

import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.StackItem
import com.example.khuraak.domain.SupplementType
import com.example.khuraak.domain.Supplements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SupplementsTest {
    private val whey = StackItem.of(SupplementType.WHEY)
    private val creatine = StackItem.of(SupplementType.CREATINE)
    private val today = LocalDate.of(2026, 10, 30)

    @Test fun wheyScoopsAreLoggedAsFood() {
        val e = Supplements.entry(whey, 2.0, MealSlot.SNACK, "e1")
        assertEquals("sp:whey", e.dishId)
        assertEquals(48.0, e.nutrients.proteinG, 0.001)
        assertEquals(240.0, e.nutrients.kcal, 0.001)
        assertEquals(60.0, e.grams, 0.0)
        assertEquals("scoop", e.unit)
        assertEquals(3.0, Supplements.servingsToday(whey, listOf(e, Supplements.entry(whey, 1.0, MealSlot.DINNER, "e2"))), 0.0)
    }

    @Test fun ownLabelValuesAreUsed() {
        val mine = whey.copy(name = "MuscleBlaze Biozyme", servingG = 33.0, perServing = Nutrients(130.0, 27.0, 3.0, 1.6, 0.0))
        assertEquals(27.0, Supplements.entry(mine, 1.0, MealSlot.SNACK, "x").nutrients.proteinG, 0.0)
    }

    @Test fun streakCountsBackFromTodayOrYesterday() {
        val taken = setOf(today.minusDays(1), today.minusDays(2), today.minusDays(3), today.minusDays(5))
        val f = { d: LocalDate -> if (d in taken) setOf("creatine") else emptySet() }
        assertEquals(3, Supplements.streak("creatine", f, today))          // not ticked today yet: streak still 3
        val withToday = { d: LocalDate -> if (d in taken || d == today) setOf("creatine") else emptySet() }
        assertEquals(4, Supplements.streak("creatine", withToday, today))
        assertEquals(0, Supplements.streak("creatine", { emptySet() }, today))
    }

    @Test fun weekCountAndPending() {
        val start = LocalDate.of(2026, 10, 19)
        val f = { d: LocalDate -> if (d.dayOfMonth % 2 == 1) setOf("creatine") else emptySet() }   // 19,21,23,25
        assertEquals(4, Supplements.daysInWeek("creatine", f, start))
        assertEquals(listOf(creatine), Supplements.pending(listOf(whey, creatine), emptySet()))
        assertTrue(Supplements.pending(listOf(whey, creatine), setOf("creatine")).isEmpty())
    }
}
