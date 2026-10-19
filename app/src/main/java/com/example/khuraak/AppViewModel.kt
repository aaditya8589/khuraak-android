package com.example.khuraak

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.example.khuraak.data.DishRepository
import com.example.khuraak.data.LogStore
import com.example.khuraak.data.ProfileStore
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.Targets
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.ui.onboarding.OnboardingState
import java.time.LocalDate
import java.util.UUID

/** Which screen is showing. Kept in a ViewModel so it survives screen rotation. */
sealed interface Screen {
    data class Onboarding(val state: OnboardingState, val editing: Boolean) : Screen
    data object Today : Screen
    data class AddFood(val slot: MealSlot) : Screen
    data object Targets : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val profileStore = ProfileStore(app)
    private val logStore = LogStore(app)
    val dishes = DishRepository(app)

    var profile: UserProfile? by mutableStateOf(profileStore.load())
        private set
    val targets: Targets? get() = profile?.let { TargetCalculator.compute(it) }

    var date: LocalDate by mutableStateOf(LocalDate.now())
        private set
    var entries: List<LogEntry> by mutableStateOf(logStore.load(date))
        private set
    val eaten: Nutrients get() = entries.fold(Nutrients()) { acc, e -> acc + e.nutrients }

    var screen: Screen by mutableStateOf(
        if (profile != null) Screen.Today else Screen.Onboarding(OnboardingState(null), editing = false)
    )
        private set

    // ---------- navigation ----------

    fun finishOnboarding(p: UserProfile) {
        profileStore.save(p)
        profile = p
        screen = if ((screen as? Screen.Onboarding)?.editing == true) Screen.Targets else Screen.Today
    }

    fun editProfile() {
        screen = Screen.Onboarding(OnboardingState(profile), editing = true)
    }

    fun cancelEdit() { screen = Screen.Targets }
    fun showTargets() { screen = Screen.Targets }
    fun showToday() { refreshDay(); screen = Screen.Today }
    fun openAddFood(slot: MealSlot) { screen = Screen.AddFood(slot) }

    // ---------- food log ----------

    /** A new day starts with an empty log, even if the app stayed open overnight. */
    fun refreshDay() {
        val today = LocalDate.now()
        if (today != date) {
            date = today
            entries = logStore.load(today)
        }
    }

    fun gramsFor(dish: Dish, count: Double): Double = Portion.grams(dish, count, profile?.katori)

    fun addEntry(slot: MealSlot, dish: Dish, quantity: Double, unit: String, grams: Double, oil: OilLevel) {
        refreshDay()
        val entry = LogEntry(
            id = UUID.randomUUID().toString(), slot = slot, dishId = dish.id, dishName = dish.name,
            quantity = quantity, unit = unit, grams = grams, oil = oil,
            nutrients = Portion.nutrients(dish, grams, oil),
        )
        entries = entries + entry
        logStore.save(date, entries)
        logStore.markRecent(dish.id)
        screen = Screen.Today
    }

    fun removeEntry(id: String) {
        entries = entries.filterNot { it.id == id }
        logStore.save(date, entries)
    }

    /** Dishes the user can eat (diet filter), recently used first. */
    fun dishesFor(query: String): List<Dish> {
        val diet = profile?.diet
        val allowed = dishes.dishes.filter { diet == null || it.allowedFor(diet) }.filter { it.matches(query) }
        val recent = logStore.recentDishIds()
        return allowed.sortedBy { d -> recent.indexOf(d.id).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    fun recentIds(): Set<String> = logStore.recentDishIds().toSet()

    /** Two protein-dense dishes that fit the user's diet, for the protein nudge. */
    fun proteinSuggestions(): List<Dish> {
        val picks = listOf("Paneer bhurji", "Grilled chicken breast", "Omelette", "Dahi",
            "Moong dal chilla", "Boiled egg", "Raw paneer")
        val diet = profile?.diet
        return picks.mapNotNull { n -> dishes.dishes.firstOrNull { it.name == n } }
            .filter { diet == null || it.allowedFor(diet) }
            .take(2)
    }
}
