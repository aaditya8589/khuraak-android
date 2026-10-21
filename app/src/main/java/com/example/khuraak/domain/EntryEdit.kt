package com.example.khuraak.domain

/** Changing a logged item: amount, oil, or which meal it's under. */
object EntryEdit {
    /**
     * The entry with a new portion. Same id, so sync updates the existing row instead of adding one.
     * Nutrients are recomputed from the dish; [dish] comes from [dishFor] (which falls back to the
     * entry itself when the dish is no longer in the app).
     */
    fun edit(entry: LogEntry, dish: Dish, quantity: Double, unit: String, grams: Double, oil: OilLevel,
             slot: MealSlot = entry.slot): LogEntry =
        entry.copy(slot = slot, quantity = quantity, unit = unit, grams = grams, oil = oil,
            nutrients = Portion.nutrients(dish, grams, oil))

    /**
     * A dish to edit [entry] with when its dish isn't found (e.g. a scanned product removed later):
     * per-100 g values from what was logged, same unit size, oil not adjustable.
     */
    fun fallbackDish(entry: LogEntry): Dish {
        val per100 = if (entry.grams > 0) entry.nutrients * (100 / entry.grams) else Nutrients()
        val isGrams = entry.unit == "g"
        val unitG = if (!isGrams && entry.quantity > 0) entry.grams / entry.quantity else 100.0
        return Dish(entry.dishId, entry.dishName, emptyList(), "logged", "any",
            if (isGrams) "portion" else entry.unit, unitG, null, false, mapOf(OilLevel.NORMAL to per100))
    }

    /** Settings to open the portion picker with, matching how the entry was logged. */
    fun initialCount(entry: LogEntry): Double = if (entry.unit == "g") 1.0 else entry.quantity
    fun initialGrams(entry: LogEntry): Double? = if (entry.unit == "g") entry.grams else null
}
