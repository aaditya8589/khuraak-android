package com.example.khuraak.domain

/** One bubble in the recipe chat. */
sealed interface ChatMessage {
    val id: Long

    data class User(override val id: Long, val text: String) : ChatMessage

    data class Bot(
        override val id: Long,
        val text: String,
        val suggestions: List<RecipeSuggestion> = emptyList(),
        /** Set on library answers: the question to send if the user taps "Ask AI instead". */
        val askAiQuery: String? = null,
        val fromAi: Boolean = false,
        val loading: Boolean = false,
    ) : ChatMessage
}

object ChatSlots {
    /** Meal to log a recipe under, from the time of day. */
    fun forHour(hour: Int): MealSlot = when (hour) {
        in 4..10 -> MealSlot.BREAKFAST
        in 11..15 -> MealSlot.LUNCH
        in 16..18 -> MealSlot.SNACK
        else -> MealSlot.DINNER
    }
}
