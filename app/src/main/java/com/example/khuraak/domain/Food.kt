package com.example.khuraak.domain

enum class OilLevel(val label: String, val key: String) {
    LIGHT("Light", "light"), NORMAL("Normal", "normal"), RICH("Rich", "rich"),
}

enum class MealSlot(val label: String) {
    BREAKFAST("Breakfast"), LUNCH("Lunch"), SNACK("Snacks"), DINNER("Dinner"),
}

data class Nutrients(
    val kcal: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fibreG: Double = 0.0,
) {
    operator fun times(f: Double) = Nutrients(kcal * f, proteinG * f, carbsG * f, fatG * f, fibreG * f)
    operator fun plus(o: Nutrients) =
        Nutrients(kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG, fatG + o.fatG, fibreG + o.fibreG)
}

data class Dish(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val category: String,
    val diet: String,               // "veg", "egg" or "nonveg"
    val unit: String,               // "katori", "piece" or "glass"
    val unitG: Double,
    val density: Double?,           // g per ml, for household katori sizes
    val hasFat: Boolean,
    val per100g: Map<OilLevel, Nutrients>,
) {
    fun nutrientsPer100g(oil: OilLevel): Nutrients =
        per100g[if (hasFat) oil else OilLevel.NORMAL] ?: per100g.getValue(OilLevel.NORMAL)

    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        return q.isEmpty() || name.lowercase().contains(q) || aliases.any { it.lowercase().contains(q) }
    }

    /** Packaged products ("any") are always shown; the user scanned them. */
    fun allowedFor(diet: DietType): Boolean = this.diet == "any" || when (diet) {
        DietType.VEG, DietType.JAIN -> this.diet == "veg"
        DietType.EGG -> this.diet != "nonveg"
        DietType.NON_VEG -> true
    }
}

/** One logged item. Nutrients are stored as eaten, so later data fixes don't rewrite history. */
data class LogEntry(
    val id: String,
    val slot: MealSlot,
    val dishId: String,
    val dishName: String,
    val quantity: Double,
    val unit: String,               // dish unit, or "g" when entered in grams
    val grams: Double,
    val oil: OilLevel,
    val nutrients: Nutrients,
)

object Portion {
    /** A served katori is not filled to the brim; about 3/4 full matches typical servings. */
    const val KATORI_FILL = 0.75

    fun grams(dish: Dish, count: Double, katori: KatoriSize?): Double =
        if (dish.unit == "katori" && katori != null && dish.density != null) {
            count * katori.volumeMl * dish.density * KATORI_FILL
        } else {
            count * dish.unitG
        }

    fun nutrients(dish: Dish, grams: Double, oil: OilLevel): Nutrients =
        dish.nutrientsPer100g(oil) * (grams / 100.0)

    fun describe(quantity: Double, unit: String, grams: Double): String {
        val q = if (quantity % 1.0 == 0.0) quantity.toInt().toString() else quantity.toString()
        return if (unit == "g") "${grams.toInt()} g" else "$q $unit · ${grams.toInt()} g"
    }
}
