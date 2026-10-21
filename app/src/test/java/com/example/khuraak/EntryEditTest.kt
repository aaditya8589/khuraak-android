package com.example.khuraak

import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.EntryEdit
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EntryEditTest {
    private val roti = Dish("NI001", "Roti", listOf("chapati"), "bread", "veg", "piece", 40.0, null, false,
        mapOf(OilLevel.NORMAL to Nutrients(240.0, 7.9, 48.1, 1.1, 8.5)))
    private val dal = Dish("NI029", "Arhar dal tadka", emptyList(), "dal", "veg", "katori", 150.0, 1.0, true,
        mapOf(OilLevel.LIGHT to Nutrients(80.0, 4.5, 10.0, 2.0, 2.0), OilLevel.NORMAL to Nutrients(95.0, 4.5, 10.0, 3.5, 2.0),
            OilLevel.RICH to Nutrients(110.0, 4.5, 10.0, 5.0, 2.0)))

    private val twoRoti = LogEntry("e1", MealSlot.LUNCH, "NI001", "Roti", 2.0, "piece", 80.0, OilLevel.NORMAL,
        Portion.nutrients(roti, 80.0, OilLevel.NORMAL))

    @Test fun twoRotiToThreeKeepsIdAndRecomputes() {
        val e = EntryEdit.edit(twoRoti, roti, 3.0, "piece", 120.0, OilLevel.NORMAL)
        assertEquals("e1", e.id)
        assertEquals(3.0, e.quantity, 0.0)
        assertEquals(288.0, e.nutrients.kcal, 0.01)
        assertEquals(MealSlot.LUNCH, e.slot)
    }

    @Test fun switchOilToLightAndMoveMeal() {
        val logged = LogEntry("e2", MealSlot.LUNCH, "NI029", "Arhar dal tadka", 1.0, "katori", 150.0, OilLevel.NORMAL,
            Portion.nutrients(dal, 150.0, OilLevel.NORMAL))
        val e = EntryEdit.edit(logged, dal, 1.0, "katori", 150.0, OilLevel.LIGHT, MealSlot.DINNER)
        assertEquals(120.0, e.nutrients.kcal, 0.01)
        assertEquals(OilLevel.LIGHT, e.oil)
        assertEquals(MealSlot.DINNER, e.slot)
    }

    @Test fun fallbackDishReproducesLoggedValues() {
        val d = EntryEdit.fallbackDish(twoRoti)
        assertEquals(40.0, d.unitG, 0.0)
        // editing to the same portion gives the same numbers; doubling doubles them
        assertEquals(twoRoti.nutrients.kcal, Portion.nutrients(d, 80.0, OilLevel.NORMAL).kcal, 0.01)
        assertEquals(twoRoti.nutrients.kcal * 2, Portion.nutrients(d, 160.0, OilLevel.NORMAL).kcal, 0.01)
    }

    @Test fun gramsEntriesOpenInGrams() {
        val g = twoRoti.copy(quantity = 90.0, unit = "g", grams = 90.0)
        assertEquals(90.0, EntryEdit.initialGrams(g)!!, 0.0)
        assertNull(EntryEdit.initialGrams(twoRoti))
        assertEquals(2.0, EntryEdit.initialCount(twoRoti), 0.0)
    }
}
