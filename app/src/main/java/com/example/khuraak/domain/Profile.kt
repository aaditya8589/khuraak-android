package com.example.khuraak.domain

enum class Sex(val label: String) { MALE("Male"), FEMALE("Female") }

/**
 * Daily movement OUTSIDE workouts (steps, job, travel). Workouts are counted
 * separately in [Training], because gym days used to inflate this a lot.
 */
enum class Activity(val label: String, val detail: String, val factor: Double) {
    SEDENTARY("Mostly sitting", "Desk job or classes, under about 5,000 steps", 1.2),
    LIGHT("On my feet some of the day", "Walking around a fair bit, 5,000 to 10,000 steps", 1.375),
    MODERATE("On my feet most of the day", "Physical job or 10,000+ steps", 1.55);

    companion object {
        /** Reads saved values, including the old "very_active" option (now MODERATE). */
        fun parse(s: String): Activity =
            if (s.equals("very_active", ignoreCase = true)) MODERATE else valueOf(s.uppercase())
    }
}

/** Workouts a week: gym, sport or home training. Counted conservatively. */
enum class Training(val label: String, val detail: String, val sessionsPerWeek: Int) {
    NONE("I don't work out", "Or only now and then", 0),
    SOME("1 to 3 days a week", "Gym, sport or home workouts", 2),
    REGULAR("4 to 6 days a week", "Gym, sport or home workouts", 5);

    companion object {
        fun parse(s: String?): Training =
            entries.firstOrNull { it.name.equals(s, ignoreCase = true) } ?: NONE
    }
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
    val training: Training = Training.NONE,
)
