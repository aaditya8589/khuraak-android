package com.example.khuraak

import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Repeat
import com.example.khuraak.domain.SavedMeal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatTest {
    private val roti = LogEntry("a", MealSlot.LUNCH, "NI001", "Roti", 2.0, "piece", 80.0, OilLevel.NORMAL,
        Nutrients(192.0, 6.3, 38.5, 0.9, 6.8))
    private val dal = LogEntry("b", MealSlot.LUNCH, "NI031", "Dal tadka", 1.0, "katori", 150.0, OilLevel.LIGHT,
        Nutrients(140.0, 7.0, 18.0, 4.0, 3.0))

    @Test fun copyKeepsPortionsAndNutrientsButNewIds() {
        var n = 0
        val copied = Repeat.toEntries(Repeat.toItems(listOf(roti, dal)), MealSlot.DINNER) { "new${n++}" }
        assertEquals(listOf("new0", "new1"), copied.map { it.id })
        assertTrue(copied.all { it.slot == MealSlot.DINNER })
        assertEquals(roti.copy(id = "new0", slot = MealSlot.DINNER), copied[0])
        assertEquals(OilLevel.LIGHT, copied[1].oil)
    }

    @Test fun savedMealTotalsAndSummary() {
        val m = SavedMeal("m", "My usual lunch", Repeat.toItems(listOf(roti, dal)))
        assertEquals(332.0, m.nutrients.kcal, 0.001)
        assertEquals(13.3, m.nutrients.proteinG, 0.001)
        assertEquals("roti, dal tadka", m.summary)
    }

    @Test fun defaultName() = assertEquals("My usual breakfast", Repeat.defaultName(MealSlot.BREAKFAST))
}
