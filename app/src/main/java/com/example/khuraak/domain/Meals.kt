package com.example.khuraak.domain

/** One item of a saved meal: a log entry without its id, day or slot. */
data class MealItem(
    val dishId: String,
    val dishName: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val oil: OilLevel,
    val nutrients: Nutrients,
)

/** A meal the user eats often, e.g. "My usual breakfast". */
data class SavedMeal(val id: String, val name: String, val items: List<MealItem>) {
    val nutrients: Nutrients get() = items.fold(Nutrients()) { acc, i -> acc + i.nutrients }
    val summary: String get() = items.joinToString(", ") { it.dishName.lowercase() }
}

/** Copying meals: yesterday's lunch, or a saved meal, into a slot today. */
object Repeat {
    fun toItems(entries: List<LogEntry>): List<MealItem> = entries.map {
        MealItem(it.dishId, it.dishName, it.quantity, it.unit, it.grams, it.oil, it.nutrients)
    }

    /** Fresh log entries (new ids) for [slot]. Nutrients are copied as they were eaten. */
    fun toEntries(items: List<MealItem>, slot: MealSlot, newId: () -> String): List<LogEntry> = items.map {
        LogEntry(newId(), slot, it.dishId, it.dishName, it.quantity, it.unit, it.grams, it.oil, it.nutrients)
    }

    fun defaultName(slot: MealSlot): String = "My usual ${slot.label.lowercase()}"
}
