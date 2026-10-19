package com.example.khuraak

import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.KatoriSize
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortionTest {
    private val dal = Dish(
        "NI029", "Arhar dal tadka", listOf("toor dal", "peeli dal"), "dal", "veg", "katori", 150.0, 1.0, true,
        mapOf(
            OilLevel.LIGHT to Nutrients(80.8, 4.6),
            OilLevel.NORMAL to Nutrients(89.0, 4.5),
            OilLevel.RICH to Nutrients(97.0, 4.5),
        ),
    )
    private val roti = Dish(
        "NI001", "Roti", listOf("chapati", "phulka"), "bread", "veg", "piece", 40.0, null, false,
        mapOf(OilLevel.NORMAL to Nutrients(240.2, 7.9)),
    )
    private val egg = roti.copy(id = "E", name = "Boiled egg", diet = "egg")

    @Test fun defaultKatoriUsesDatabaseGrams() =
        assertEquals(300.0, Portion.grams(dal, 2.0, null), 0.01)

    @Test fun mediumKatoriMatchesDefaultServing() =
        assertEquals(150.0, Portion.grams(dal, 1.0, KatoriSize.MEDIUM), 0.01)

    @Test fun largeKatoriCountsMore() =
        assertEquals(187.5, Portion.grams(dal, 1.0, KatoriSize.LARGE), 0.01)

    @Test fun piecesIgnoreKatoriSize() =
        assertEquals(80.0, Portion.grams(roti, 2.0, KatoriSize.LARGE), 0.01)

    @Test fun twoRotisAre192Kcal() =
        assertEquals(192.2, Portion.nutrients(roti, 80.0, OilLevel.NORMAL).kcal, 0.1)

    @Test fun richDalHasMoreCalories() {
        val light = Portion.nutrients(dal, 150.0, OilLevel.LIGHT).kcal
        val rich = Portion.nutrients(dal, 150.0, OilLevel.RICH).kcal
        assertTrue(rich > light)
    }

    @Test fun dishWithoutFatIgnoresOilLevel() =
        assertEquals(
            Portion.nutrients(roti, 40.0, OilLevel.NORMAL).kcal,
            Portion.nutrients(roti, 40.0, OilLevel.RICH).kcal, 0.001,
        )

    @Test fun searchMatchesHinglishAliases() {
        assertTrue(roti.matches("chapati"))
        assertTrue(dal.matches("PEELI"))
        assertFalse(dal.matches("paneer"))
    }

    @Test fun dietFilter() {
        assertFalse(egg.allowedFor(DietType.VEG))
        assertTrue(egg.allowedFor(DietType.EGG))
        assertTrue(roti.allowedFor(DietType.JAIN))
    }

    @Test fun describePortion() {
        assertEquals("1.5 katori · 225 g", Portion.describe(1.5, "katori", 225.0))
        assertEquals("120 g", Portion.describe(120.0, "g", 120.0))
    }
}
