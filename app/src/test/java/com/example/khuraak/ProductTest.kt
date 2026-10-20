package com.example.khuraak

import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Fit
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.Product
import com.example.khuraak.domain.ProductRules
import com.example.khuraak.domain.Targets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductTest {
    private val targets = Targets(1699, 2633, 2133, 112, 47, -0.45, emptyList())
    private val chips = Product("8901491101837", "Classic Salted", "Lay's", Nutrients(544.0, 6.8, 52.0, 34.0, 3.0),
        2.0, null, 52.0, "openfoodfacts")
    private val proteinBar = Product("8906000000001", "Protein Bar", "Brand", Nutrients(400.0, 33.0, 40.0, 12.0, 5.0),
        20.0, 60.0, 60.0, "label")

    @Test fun smallSnackFits() {
        val v = ProductRules.verdict(chips, 52.0, Nutrients(1200.0, 60.0), targets)
        assertEquals(Fit.FITS, v.fit)
        assertTrue(v.detail.contains("650 kcal"))   // 2133 - 1200 - 283
    }

    @Test fun lowProteinSnackLateInDayIsHeavy() {
        val v = ProductRules.verdict(chips, 52.0, Nutrients(1500.0, 60.0), targets)  // 283 of 633 left
        assertEquals(Fit.HEAVY, v.fit)
    }

    @Test fun proteinBarIsNotHeavyEvenIfBig() {
        val v = ProductRules.verdict(proteinBar, 60.0, Nutrients(1700.0, 60.0), targets)  // 240 of 433 left, 20 g protein
        assertEquals(Fit.FITS, v.fit)
        assertTrue(!v.detail.contains("sugar"))   // 20 g/100 g x 60 g = 12 g, below the 15 g note
    }

    @Test fun goingOverSuggestsSmallerPortion() {
        val v = ProductRules.verdict(chips, 104.0, Nutrients(1900.0, 60.0), targets)   // 233 left, 566 kcal
        assertEquals(Fit.OVER, v.fit)
        assertTrue(v.detail.contains("About 42 g would fit"))
    }

    @Test fun sugarNoteWhenHigh() {
        val sweet = proteinBar.copy(sugarG = 40.0)
        val v = ProductRules.verdict(sweet, 60.0, Nutrients(0.0, 0.0), targets)
        assertTrue(v.detail.contains("24 g sugar"))
    }

    @Test fun labelCheckAcceptsRealLabel() =
        assertNull(ProductRules.labelWarning(Nutrients(544.0, 6.8, 52.0, 34.0)))

    @Test fun labelCheckCatchesPerServingMixup() =
        assertNotNull(ProductRules.labelWarning(Nutrients(150.0, 6.8, 52.0, 34.0)))

    @Test fun labelCheckCatchesImpossibleMacros() =
        assertNotNull(ProductRules.labelWarning(Nutrients(500.0, 40.0, 50.0, 30.0)))

    @Test fun productBecomesSearchableDish() {
        val d = chips.toDish()
        assertEquals("bc:8901491101837", d.id)
        assertEquals("pack", d.unit)
        assertEquals(52.0, d.unitG, 0.01)
        assertTrue(d.matches("lay"))
        assertTrue(d.allowedFor(DietType.JAIN))
    }

    @Test fun productWithoutSizesUsesHundredGrams() {
        val d = chips.copy(packG = null, servingG = null).toDish()
        assertEquals("portion", d.unit)
        assertEquals(100.0, d.unitG, 0.01)
    }
}
