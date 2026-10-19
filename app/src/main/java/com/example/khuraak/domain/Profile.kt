package com.example.khuraak.domain

enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

enum class Activity(val label: String, val detail: String, val factor: Double) {
    SEDENTARY("Mostly sitting", "Desk job or classes, no gym", 1.2),
    LIGHT("Lightly active", "Gym 1 to 3 days a week", 1.375),
    MODERATE("Active", "Gym 3 to 5 days a week", 1.55),
    VERY_ACTIVE("Very active", "Gym 6 to 7 days, or a physical job", 1.725),
}

enum class Goal(val label: String, val detail: String) {
    CUT("Lose fat", "Cut: eat a little less than you burn"),
    MAINTAIN("Stay the same", "Maintain your current weight"),
    BULK("Build muscle", "Lean bulk: eat a little more than you burn"),
}

enum class DietType(val label: String) {
    VEG("Vegetarian"), EGG("Eggetarian"), NON_VEG("Non-vegetarian"), JAIN("Jain"),
}

enum class MealSource(val label: String) {
    HOME("Home"), MESS("Hostel mess"), PG("PG / tiffin"), OUTSIDE("Mostly outside"),
}

/** Approximate volumes; the user can set their own later. */
enum class KatoriSize(val label: String, val volumeMl: Int) {
    SMALL("Small", 150), MEDIUM("Medium", 200), LARGE("Large", 250),
}

data class UserProfile(
    val sex: Sex,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val activity: Activity,
    val goal: Goal,
    val diet: DietType,
    val mealSource: MealSource,
    val katori: KatoriSize?,          // null = not set, use database defaults
)
