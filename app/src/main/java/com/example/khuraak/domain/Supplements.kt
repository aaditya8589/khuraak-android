package com.example.khuraak.domain

import java.time.LocalDate

/**
 * Supplements gym-goers commonly take. Ones with real calories (protein powders, gainers) are logged
 * as food so they count toward targets; the rest are a daily tick with a streak.
 * Nutrition is per serving, from typical Indian labels; users change it to match their tub.
 * Khuraak shows the dose from the label and doesn't recommend doses.
 */
enum class SupplementType(
    val label: String,
    val serving: String,
    val servingG: Double,
    val perServing: Nutrients?,          // null = no meaningful calories: tracked as a daily tick
    val note: String,
) {
    WHEY("Whey protein", "scoop", 30.0, Nutrients(120.0, 24.0, 3.0, 1.5, 0.0),
        "Check the label: one scoop is usually 25-35 g with 20-27 g protein."),
    PLANT_PROTEIN("Plant protein", "scoop", 33.0, Nutrients(125.0, 22.0, 4.0, 2.0, 1.0),
        "Pea or soy protein. Values vary by brand; copy them from your label."),
    MASS_GAINER("Mass gainer", "scoop", 100.0, Nutrients(380.0, 15.0, 75.0, 3.0, 1.0),
        "Gainers are mostly carbs. Serving sizes vary a lot, so set yours from the label."),
    CREATINE("Creatine", "serving", 5.0, null,
        "Works only when taken every day, so the streak matters more than the timing."),
    MULTIVITAMIN("Multivitamin", "tablet", 1.0, null, ""),
    OMEGA3("Omega-3 (fish or algal oil)", "capsule", 1.0, null, ""),
    VITAMIN_D("Vitamin D", "tablet", 1.0, null, "Take it as your doctor or the label says."),
    ;

    val hasCalories: Boolean get() = perServing != null
}

/** One supplement in the user's stack, with their own name and label values. */
data class StackItem(
    val id: String,
    val type: SupplementType,
    val name: String,
    val servingG: Double,
    val perServing: Nutrients?,
) {
    val hasCalories: Boolean get() = perServing != null
    val dishId: String get() = "sp:$id"

    companion object {
        fun of(type: SupplementType, id: String = type.name.lowercase()) =
            StackItem(id, type, type.label, type.servingG, type.perServing)
    }
}

object Supplements {
    /** The log entry for [servings] of a caloric supplement. */
    fun entry(item: StackItem, servings: Double, slot: MealSlot, id: String): LogEntry {
        val n = requireNotNull(item.perServing) { "${item.name} has no calories to log" }
        return LogEntry(id, slot, item.dishId, item.name, servings, item.type.serving, item.servingG * servings,
            OilLevel.NORMAL, n * servings)
    }

    /** Servings of [item] logged today (whey can be 2 scoops). */
    fun servingsToday(item: StackItem, todayEntries: List<LogEntry>): Double =
        todayEntries.filter { it.dishId == item.dishId }.sumOf { it.quantity }

    /** Days in a row up to today (or up to yesterday, if not ticked yet today) that [id] was taken. */
    fun streak(id: String, taken: (LocalDate) -> Set<String>, today: LocalDate): Int {
        var d = if (id in taken(today)) today else today.minusDays(1)
        var n = 0
        while (id in taken(d) && n < 366) { n++; d = d.minusDays(1) }
        return n
    }

    /** Days in [start]..[start+6] that [id] was taken. */
    fun daysInWeek(id: String, taken: (LocalDate) -> Set<String>, start: LocalDate): Int =
        (0L..6L).count { id in taken(start.plusDays(it)) }

    /** A daily (non-caloric) supplement in the stack still not ticked today. */
    fun pending(stack: List<StackItem>, takenToday: Set<String>): List<StackItem> =
        stack.filter { !it.hasCalories && it.id !in takenToday }
}
