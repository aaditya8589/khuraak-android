package com.example.khuraak

import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.CartReader
import com.example.khuraak.domain.CartScorer
import com.example.khuraak.domain.CartSource
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.Groceries
import com.example.khuraak.domain.GroceryKind
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OcrLine
import com.example.khuraak.domain.Product
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CartTest {
    private val targets = TargetCalculator.compute(
        UserProfile(Sex.MALE, 21, 175.0, 72.0, Activity.SEDENTARY, Goal.CUT, DietType.VEG, MealSource.HOME, null))
    private var n = 0
    private fun item(name: String, count: Int = 1) = CartReader.item("i${n++}", name, CartSource.TYPED, count)!!

    @Test fun classifiesByLongestKeyword() {
        assertEquals("peanut_butter", Groceries.classify("Pintola All Natural Peanut Butter 1kg")!!.id)
        assertEquals("chocolate", Groceries.classify("Cadbury Dairy Milk Silk")!!.id)
        assertEquals("milk", Groceries.classify("Amul Taaza Toned Fresh Milk")!!.id)
        assertEquals("zero_drink", Groceries.classify("Coca-Cola Zero Sugar")!!.id)
        assertEquals("noodles", Groceries.classify("Maggi 2-Minute Masala Noodles")!!.id)
        assertEquals("fruit", Groceries.classify("Watermelon")!!.id)
        assertEquals("greek_yogurt", Groceries.classify("Epigamia Greek Yogurt Blueberry")!!.id)
        assertNull(Groceries.classify("Harpic toilet cleaner"))
    }

    @Test fun sizes() {
        assertEquals(500.0 to 1, CartReader.size("500 ml", null))
        assertEquals(1000.0 to 1, CartReader.size("1 kg", null))
        assertEquals(200.0 to 2, CartReader.size("2 x 200 g", null))
        assertEquals(52.0 to 1, CartReader.size("Lay's Classic 52g", null))
        assertEquals(300.0 to 1, CartReader.size("Farm eggs 6 pcs", Groceries.byId("eggs")))
    }

    @Test fun missingSizeUsesCategoryDefault() {
        val i = item("Lays classic salted")
        assertEquals(52.0, i.packG, 0.0)
        assertTrue(i.sizeGuessed)
    }

    @Test fun junkCartScoresLowWithSwaps() {
        val cart = listOf(item("Lays Classic 52g", 3), item("Coca Cola 750 ml", 2), item("Oreo 120 g", 2),
            item("Dairy Milk 50g", 2), item("Amul Taaza milk 500 ml", 2))
        val s = CartScorer.score(cart, targets, Goal.CUT, DietType.VEG)!!
        assertTrue("score ${s.score}", s.score < 50)
        assertEquals("Needs work", s.grade)
        assertEquals(3, s.swaps.size)
        assertTrue(s.swaps.first().text.contains("Try"))
        assertTrue(s.adds.first().startsWith("Soya chunks"))
    }

    @Test fun proteinCartScoresHigh() {
        val cart = listOf(item("Paneer 200 g", 2), item("Nutrela soya chunks 200 g"), item("Amul masti dahi 1 kg"),
            item("Toned milk 1 l", 3), item("Bananas 1 kg"), item("Tomato 1 kg"), item("Onion 1 kg"), item("Toor dal 1 kg"))
        val s = CartScorer.score(cart, targets, Goal.CUT, DietType.VEG)!!
        assertTrue("score ${s.score}", s.score >= 85)
        assertTrue(s.swaps.isEmpty())
        assertTrue(s.proteinDays > 4)
    }

    @Test fun typicalCartIsOkayNotZero() {
        val cart = listOf(item("Amul Taaza milk 1 l", 2), item("Bread 400 g"), item("Eggs 6 pcs"), item("Lays 52 g", 2),
            item("Maggi 280 g"), item("Bananas 1 kg"), item("Curd 400 g"), item("Paneer 200 g"))
        val s = CartScorer.score(cart, targets, Goal.CUT, DietType.EGG)!!
        assertTrue("score ${s.score}", s.score in 50..69)
        assertTrue(s.parts.first { it.first == "Snack share" }.second > 0)
        assertTrue(s.swaps.first().text.startsWith("Maggi"))
    }

    @Test fun pantryIsListedNotScored() {
        val cart = listOf(item("Fortune sunflower oil 1 l"), item("Aashirvaad atta 5 kg"), item("Paneer 200g", 2),
            item("Curd 400 g"))
        val s = CartScorer.score(cart, targets, Goal.CUT, DietType.VEG)!!
        assertEquals(2, s.pantry.size)
        assertTrue(s.scoredKcal < 1500)
    }

    @Test fun tooLittleToScore() = assertNull(
        CartScorer.score(listOf(item("Aashirvaad atta 5 kg"), item("Coriander 100 g")), targets, Goal.CUT, DietType.VEG))

    @Test fun scannedProductUsesLabelAndInfersKind() {
        val p = Product("890", "Choco Wafer", "Brand", Nutrients(520.0, 6.0, 60.0, 28.0, 1.0), 38.0, null, 75.0, "openfoodfacts")
        val i = CartReader.fromProduct("x", p)
        assertEquals(GroceryKind.TREAT, i.kind)   // "wafer" isn't a keyword; 38 g sugar marks it a treat
        assertEquals(75.0, i.packG, 0.0)
        assertEquals(38.0 * 0.75, i.addedSugarG, 0.01)
    }

    @Test fun readsBlinkitStyleScreenshot() {
        var y = 0
        fun l(t: String, left: Int = 180) = OcrLine(t, left, y, left + 300, (y + 30).also { y += 45 })
        val lines = listOf(l("Delivery in 9 minutes", 40), l("Lay's India's Magic Masala Potato Chips"), l("1", 560), l("52 g"),
            l("₹20", 600), l("Amul Taaza Toned Fresh Milk"), l("2", 560), l("500 ml"), l("₹27", 600),
            l("Harpic Power Plus Toilet Cleaner"), l("1", 560), l("500 ml"), l("₹99", 600),
            l("Bill details", 40), l("Items total ₹146", 40))
        var k = 0
        val (items, unknown) = CartReader.fromScreenshot(lines) { "s${k++}" }
        assertEquals(listOf("chips", "milk"), items.map { it.categoryId })
        assertEquals(52.0, items[0].packG, 0.0)
        assertEquals(2, items[1].count)
        assertEquals(listOf("Harpic Power Plus Toilet Cleaner"), unknown)
    }

    /** Laid out like a real Zepto cart screenshot (720 px wide), including text printed on the product photos. */
    @Test fun readsZeptoCartIgnoringPhotoText() {
        fun l(t: String, left: Int, top: Int, h: Int = 26) = OcrLine(t, left, top, left + 20 * t.length, top + h)
        val lines = listOf(
            l("Savings worth ₹31", 52, 230, 30), l("with Zepto Club", 52, 268), l("Earn 1", 110, 412), l("Z-Coins", 100, 438),
            l("Saved ₹30", 260, 412), l("on delivery", 255, 438), l("Priority", 470, 412), l("Delivery", 468, 438),
            l("Few items in your cart are ineligible for cashback", 104, 492),
            l("Schedule for later", 140, 595, 28), l("Instant delivery is unavailable", 140, 627), l("Schedule", 552, 610),
            l("Nandini Goodlife Milk UHT", 174, 705), l("Goodlife", 80, 712, 9), l("1", 590, 708, 28),
            l("(Pouch Brik)", 174, 735), l("₹36", 620, 758), l("1 pack (500 ml)", 174, 770, 20),
            l("Pepsi Zero Sugar Soft Drink |", 174, 838), l("2", 590, 841, 28), l("PEPSI", 90, 860, 10),
            l("Carbonated Beverage", 174, 868), l("₹40", 620, 891), l("1 pc (400 ml)", 174, 903, 20),
            l("Cornitos Nacho Chips | Sizzlin", 174, 971), l("1", 590, 974, 28), l("CORNITOS", 66, 988, 9),
            l("Jalapeno | Crunchy & Enjoyable", 174, 1001), l("Nacho Crisps", 70, 1000, 7), l("₹35 ₹34", 575, 1024),
            l("1 pack (41 g)", 174, 1036, 20),
            l("Coupons & offers", 50, 1130, 28), l("Save ₹50 with DELIGHT50", 140, 1183), l("Shop for ₹1125 more to apply", 140, 1213),
            l("View all coupons", 140, 1250), l("Redeemed 38.77 Z-Coins", 94, 1335), l("To Pay", 24, 1435), l("₹71.23", 24, 1470, 30),
            l("Select delivery options", 272, 1430, 30),
        )
        var k = 0
        val (items, unknown) = CartReader.fromScreenshot(lines) { "z${k++}" }
        assertEquals(listOf("milk", "zero_drink", "chips"), items.map { it.categoryId })
        assertEquals(listOf(500.0, 400.0, 41.0), items.map { it.packG })
        assertEquals(listOf(1, 2, 1), items.map { it.count })
        assertTrue(items.none { it.sizeGuessed })
        assertTrue(unknown.isEmpty())
        assertEquals(0.0, items[1].total.kcal, 0.0)
    }

    @Test fun zeroSugarDrinksAreNotSugary() {
        assertEquals("zero_drink", Groceries.classify("Pepsi Zero Sugar Soft Drink | Carbonated Beverage")!!.id)
        assertEquals("zero_drink", Groceries.classify("Coca-Cola Diet Coke Soft Drink")!!.id)
        assertEquals("soft_drink", Groceries.classify("Thums Up Soft Drink 750 ml")!!.id)
    }

    @Test fun productNamesWithUiWordsInsideAreKept() {
        var y = 0
        fun l(t: String, left: Int = 180) = OcrLine(t, left, y, left + 300, (y + 30).also { y += 45 })
        val (items, _) = CartReader.fromScreenshot(listOf(l("Nescafe Cold Coffee Drink"), l("180 ml"), l("1", 560))) { "c" }
        assertEquals("flavoured_milk", items.single().categoryId)
    }

    @Test fun labelCorrection() {
        val cheese = item("Amul Cheese Block 200 g")
        assertEquals(580.0, cheese.total.kcal, 1.0)              // typical estimate
        val fixed = cheese.withLabel(200.0, 289.0, 20.0, null)
        assertEquals(578.0, fixed.total.kcal, 0.01)
        assertEquals(40.0, fixed.total.proteinG, 0.01)
        assertTrue(fixed.fromLabel)
        // carbs and fat scaled so the macros still add up to the label energy
        val n = fixed.per100g
        assertEquals(289.0, 4 * n.proteinG + 4 * n.carbsG + 9 * n.fatG, 3.0)
    }
}
