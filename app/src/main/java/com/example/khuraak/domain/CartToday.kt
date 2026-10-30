package com.example.khuraak.domain

import kotlin.math.roundToInt

/** What's left of today's targets, from the food log. */
data class TodayStatus(val kcalLeft: Int, val proteinLeft: Int, val calorieTarget: Int)

/**
 * Personal notes for a cart, based on what's been eaten today. A cart lasts days, so these are about
 * what you'd eat today from it: a treat that would use up the day, and protein still missing.
 */
object CartToday {
    const val MAX_TIPS = 3
    /** Protein still needed before it's worth mentioning. */
    const val PROTEIN_GAP_G = 15
    /** A treat pack is worth flagging when it's at least this share of what's left. */
    const val TREAT_SHARE = 0.6

    fun tips(items: List<CartItem>, today: TodayStatus, diet: DietType): List<String> {
        val out = mutableListOf<String>()
        val food = items.filter { it.kind != GroceryKind.PANTRY }
        val treats = food.filter { it.kind == GroceryKind.TREAT }
        val biggestTreat = treats.maxByOrNull { packKcal(it) }

        // ---- calories ----
        if (today.kcalLeft <= 0) {
            if (treats.isNotEmpty()) {
                out += "You've already reached today's %,d kcal. Keep the snacks in this cart for another day."
                    .format(today.calorieTarget)
            }
        } else if (biggestTreat != null && packKcal(biggestTreat) >= TREAT_SHARE * today.kcalLeft) {
            val pack = packKcal(biggestTreat)
            out += if (pack > today.kcalLeft) {
                "You've got %,d kcal left today. One %s is %,d kcal, more than all of it."
                    .format(today.kcalLeft, shortName(biggestTreat), pack)
            } else {
                "You've got %,d kcal left today. One %s is %,d kcal, %d%% of that."
                    .format(today.kcalLeft, shortName(biggestTreat), pack, (100.0 * pack / today.kcalLeft).roundToInt())
            }
        }

        // ---- protein ----
        if (today.proteinLeft >= PROTEIN_GAP_G) {
            val protein = food.filter { (it.kind == GroceryKind.PROTEIN || it.kind == GroceryKind.DAIRY) && packProtein(it) >= 6 }
                .maxByOrNull { packProtein(it) }
            if (protein != null) {
                val p = packProtein(protein)
                out += if (p >= today.proteinLeft) {
                    "You still need ${today.proteinLeft} g protein today. One ${shortName(protein)} ($p g) covers all of it."
                } else {
                    "You still need ${today.proteinLeft} g protein today. One ${shortName(protein)} covers $p g of it."
                }
            } else {
                val add = proteinAdd(diet)
                out += if (biggestTreat != null) {
                    "You're ${today.proteinLeft} g short on protein today and nothing here is quick protein. " +
                        "Add $add instead of the ${shortName(biggestTreat)}."
                } else {
                    "You're ${today.proteinLeft} g short on protein today and nothing here is quick protein. Add $add."
                }
            }
        } else if (today.proteinLeft <= 0 && out.isEmpty()) {
            out += "Today's protein target is already done. Nice."
        }
        return out.take(MAX_TIPS)
    }

    /** One pack's calories (not the whole quantity: you'd eat one pack today, not all three). */
    fun packKcal(i: CartItem): Int = (i.per100g.kcal * i.packG / 100).roundToInt()

    fun packProtein(i: CartItem): Int = (i.per100g.proteinG * i.packG / 100).roundToInt()

    /** "Haldiram's Aloo Bhujia 400 g | Crunchy" → "Haldiram's Aloo Bhujia". */
    fun shortName(i: CartItem): String {
        val clean = i.name.substringBefore("|").substringBefore("(")
            .replace(Regex("\\b\\d+(\\.\\d+)?\\s*(kg|g|gm|ml|l|ltr|pcs|pc)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ").trim()
        val words = clean.split(" ").filter { it.isNotEmpty() }
        return (if (words.size > 5) words.take(5).joinToString(" ") else clean).ifEmpty { i.category?.label ?: i.name }
    }

    private fun proteinAdd(diet: DietType): String = when (diet) {
        DietType.NON_VEG -> "chicken breast (250 g, about 55 g protein) or eggs"
        DietType.EGG -> "eggs (6 eggs, about 39 g protein) or paneer"
        DietType.VEG -> "paneer (200 g, 36 g protein) or Greek yogurt"
        DietType.JAIN -> "paneer (200 g, 36 g protein) or Greek yogurt"
    }
}
