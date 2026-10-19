package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.KatoriSize
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.UserProfile

/**
 * Saves the profile on the phone. Simple for now; moves to the backend
 * once sign-in is added.
 */
class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("khuraak_profile", Context.MODE_PRIVATE)

    fun save(p: UserProfile) {
        prefs.edit()
            .putString("sex", p.sex.name)
            .putInt("age", p.age)
            .putFloat("height_cm", p.heightCm.toFloat())
            .putFloat("weight_kg", p.weightKg.toFloat())
            .putString("activity", p.activity.name)
            .putString("goal", p.goal.name)
            .putString("diet", p.diet.name)
            .putString("meal_source", p.mealSource.name)
            .putString("katori", p.katori?.name)
            .apply()
    }

    fun load(): UserProfile? {
        return try {
            UserProfile(
                sex = Sex.valueOf(prefs.getString("sex", null) ?: return null),
                age = prefs.getInt("age", 0),
                heightCm = prefs.getFloat("height_cm", 0f).toDouble(),
                weightKg = prefs.getFloat("weight_kg", 0f).toDouble(),
                activity = Activity.valueOf(prefs.getString("activity", null) ?: return null),
                goal = Goal.valueOf(prefs.getString("goal", null) ?: return null),
                diet = DietType.valueOf(prefs.getString("diet", null) ?: return null),
                mealSource = MealSource.valueOf(prefs.getString("meal_source", null) ?: return null),
                katori = prefs.getString("katori", null)?.let { KatoriSize.valueOf(it) },
            ).takeIf { it.age >= 18 }
        } catch (e: IllegalArgumentException) {
            null  // saved data from an older version; ask again
        }
    }
}
