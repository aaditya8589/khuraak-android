package com.example.khuraak.domain

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** A packaged food found by barcode. Nutrition is per 100 g (or 100 ml). */
data class Product(
    val barcode: String,
    val name: String,
    val brand: String?,
    val per100g: Nutrients,
    val sugarG: Double?,            // per 100 g
    val servingG: Double?,
    val packG: Double?,
    val source: String,             // "khuraak", "openfoodfacts" or "label"
) {
    val displayName: String get() = if (brand.isNullOrBlank()) name else "$brand $name"

    /** Dish id used in the food log and search, so scanned products behave like dishes. */
    val dishId: String get() = "bc:$barcode"

    /** Lets a saved product appear in search and the portion picker like any dish. */
    fun toDish(): Dish {
        val (unit, grams) = when {
            packG != null && packG in 5.0..500.0 -> "pack" to packG
            servingG != null && servingG > 0 -> "serving" to servingG
            else -> "portion" to 100.0
        }
        return Dish(dishId, displayName, listOf(barcode), "packaged", "any", unit, grams, null, false,
            mapOf(OilLevel.NORMAL to per100g))
    }
}

enum class Fit { FITS, HEAVY, OVER }

data class Verdict(val fit: Fit, val headline: String, val detail: String)

object ProductRules {
    /**
     * Goal-aware verdict for eating [grams] of [product] now.
     * OVER: goes past today's calorie target.
     * HEAVY: takes over a third of what's left while giving little protein.
     */
    fun verdict(product: Product, grams: Double, eaten: Nutrients, targets: Targets): Verdict {
        val item = product.per100g * (grams / 100)
        val kcalLeftNow = targets.calorieTarget - eaten.kcal
        val kcalLeftAfter = kcalLeftNow - item.kcal
        val proteinLeftAfter = max(0.0, targets.proteinG - eaten.proteinG - item.proteinG)
        val sugar = product.sugarG?.let { it * grams / 100 }
        val sugarNote = if (sugar != null && sugar >= 15) " It has ${sugar.roundToInt()} g sugar." else ""

        if (kcalLeftAfter < 0) {
            val fitsG = if (product.per100g.kcal > 0) floor(max(0.0, kcalLeftNow) / product.per100g.kcal * 100) else 0.0
            val smaller = if (fitsG >= 10) " About ${fitsG.roundToInt()} g would fit." else ""
            return Verdict(Fit.OVER, "Over today's calories",
                "This puts you ${(-kcalLeftAfter).roundToInt()} kcal over your target.$smaller$sugarNote")
        }
        val share = if (kcalLeftNow > 0) item.kcal / kcalLeftNow else 1.0
        val proteinPer100kcal = if (item.kcal > 0) item.proteinG / item.kcal * 100 else 0.0
        if (share > 0.35 && proteinPer100kcal < 5) {
            return Verdict(Fit.HEAVY, "Uses a lot of today's calories",
                "${(share * 100).roundToInt()}% of what's left, with only ${item.proteinG.roundToInt()} g protein.$sugarNote")
        }
        return Verdict(Fit.FITS, "Fits today",
            "After this: ${kcalLeftAfter.roundToInt()} kcal and ${proteinLeftAfter.roundToInt()} g protein left.$sugarNote")
    }

    /**
     * Sanity check for numbers typed from a label. Returns a warning, or null if they look right.
     * Calories should roughly equal 4 x protein + 4 x carbs + 9 x fat.
     */
    fun labelWarning(n: Nutrients): String? {
        val macroGrams = n.proteinG + n.carbsG + n.fatG
        if (n.kcal <= 0 || n.kcal > 900) return "Calories per 100 g should be between 1 and 900."
        if (macroGrams > 100) return "Protein + carbs + fat can't be more than 100 g per 100 g. Check the per-100 g column."
        val calc = 4 * n.proteinG + 4 * n.carbsG + 9 * n.fatG
        if (calc > 0 && abs(n.kcal - calc) > max(0.25 * calc, 25.0)) {
            return "Calories don't match protein, carbs and fat (expected about ${calc.roundToInt()} kcal). " +
                "Make sure you copied the per-100 g column, not per serving."
        }
        return null
    }
}
