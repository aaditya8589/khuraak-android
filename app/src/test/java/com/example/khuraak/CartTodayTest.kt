package com.example.khuraak

import com.example.khuraak.domain.CartReader
import com.example.khuraak.domain.CartSource
import com.example.khuraak.domain.CartToday
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.TodayStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CartTodayTest {
    private var n = 0
    private fun item(name: String, count: Int = 1) = CartReader.item("t${n++}", name, CartSource.TYPED, count)!!
    private fun today(kcal: Int, protein: Int) = TodayStatus(kcal, protein, 1800)

    @Test fun treatBiggerThanWhatsLeft() {
        val tips = CartToday.tips(listOf(item("Ferrero Rocher Chocolate Gift Pack 300 g"), item("Amul Taaza milk 500 ml")),
            today(500, 10), DietType.VEG)
        assertEquals("You've got 500 kcal left today. One Ferrero Rocher Chocolate Gift Pack is 1,605 kcal, more than all of it.",
            tips.first())
    }

    @Test fun treatShareOfWhatsLeft() {
        val tips = CartToday.tips(listOf(item("Lays Classic 52 g")), today(400, 0), DietType.VEG)
        assertTrue(tips.first(), tips.first().contains("281 kcal, 70% of that"))
    }

    @Test fun onePackCountsNotTheWholeQuantity() {
        // three packs of chips: one pack is 281 kcal, well under 1,200 left
        val tips = CartToday.tips(listOf(item("Lays Classic 52 g", 3)), today(1200, 0), DietType.VEG)
        assertTrue(tips.none { it.contains("kcal left") })
    }

    @Test fun proteinInCartCoversTheGap() {
        val tips = CartToday.tips(listOf(item("Amul Malai Paneer 200 g"), item("Haldiram Aloo Bhujia 200 g")),
            today(900, 40), DietType.VEG)
        assertTrue(tips.any { it == "You still need 40 g protein today. One Amul Malai Paneer covers 36 g of it." })
    }

    @Test fun noProteinSuggestsSwapForTheTreat() {
        val tips = CartToday.tips(listOf(item("Haldiram Aloo Bhujia 200 g"), item("Coke 750 ml")), today(900, 40), DietType.VEG)
        assertTrue(tips.last(), tips.last().startsWith("You're 40 g short on protein today"))
        assertTrue(tips.last(), tips.last().contains("Add paneer (200 g, 36 g protein) or Greek yogurt instead of the Haldiram Aloo Bhujia."))
        val egg = CartToday.tips(listOf(item("Haldiram Aloo Bhujia 200 g")), today(900, 40), DietType.EGG)
        assertTrue(egg.last().contains("Add eggs"))
    }

    @Test fun alreadyOverToday() {
        val tips = CartToday.tips(listOf(item("Oreo 120 g")), today(-150, 0), DietType.VEG)
        assertEquals("You've already reached today's 1,800 kcal. Keep the snacks in this cart for another day.", tips.first())
    }

    @Test fun pantryIgnoredAndProteinDone() {
        val tips = CartToday.tips(listOf(item("Aashirvaad atta 5 kg"), item("Fortune oil 1 l")), today(800, 0), DietType.VEG)
        assertEquals(listOf("Today's protein target is already done. Nice."), tips)
    }

    @Test fun shortNames() {
        assertEquals("Cornitos Nacho Chips", CartToday.shortName(item("Cornitos Nacho Chips | Sizzlin Jalapeno 41 g")))
        assertEquals("Amul Taaza Toned Fresh Milk", CartToday.shortName(item("Amul Taaza Toned Fresh Milk (Pouch) 500 ml")))
    }
}
