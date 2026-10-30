package com.example.khuraak

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.khuraak.data.DishRepository
import com.example.khuraak.data.LogStore
import com.example.khuraak.data.ProductRepository
import com.example.khuraak.data.ProfileStore
import com.example.khuraak.data.SupabaseApi
import com.example.khuraak.data.SupabaseConfig
import com.example.khuraak.data.SyncManager
import com.example.khuraak.data.WeightStore
import com.example.khuraak.data.MealStore
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import kotlin.math.roundToInt
import com.example.khuraak.domain.Portion
import com.example.khuraak.domain.Product
import com.example.khuraak.domain.ProductRules
import com.example.khuraak.domain.Verdict
import com.example.khuraak.domain.Adaptive
import com.example.khuraak.domain.DayIntake
import com.example.khuraak.domain.Suggestion
import com.example.khuraak.domain.TrendPoint
import com.example.khuraak.domain.WeighIn
import com.example.khuraak.domain.Repeat
import com.example.khuraak.domain.SavedMeal
import com.example.khuraak.domain.WeeklyReports
import com.example.khuraak.domain.CartItem
import com.example.khuraak.domain.CartReader
import com.example.khuraak.domain.CartScore
import com.example.khuraak.domain.CartScorer
import com.example.khuraak.domain.CartSource
import com.example.khuraak.domain.OcrLine
import com.example.khuraak.domain.TargetCalculator
import com.example.khuraak.domain.Targets
import com.example.khuraak.domain.UserProfile
import com.example.khuraak.ui.onboarding.OnboardingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.util.UUID

/** Which screen is showing. Kept in a ViewModel so it survives screen rotation. */
sealed interface Screen {
    data class Onboarding(val state: OnboardingState, val editing: Boolean) : Screen
    data object Today : Screen
    data class AddFood(val slot: MealSlot) : Screen
    data object Targets : Screen
    data object Account : Screen
    data class ProductScan(val slot: MealSlot, val barcode: String) : Screen
    data object Progress : Screen
    data object Cart : Screen
    data object Reminders : Screen
    data object Chat : Screen
    data object Supplements : Screen
    data class WeekReport(val weekStart: java.time.LocalDate, val fromToday: Boolean = false) : Screen
}

/** Result of looking up a scanned barcode. */
sealed interface Lookup {
    data object Loading : Lookup
    data class Found(val product: Product) : Lookup
    data object NotFound : Lookup
    data class Failed(val message: String) : Lookup
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val profileStore = ProfileStore(app)
    private val logStore = LogStore(app)
    private val api = SupabaseApi(app)
    private val sync = SyncManager(api, logStore)
    val dishes = DishRepository(app)
    private val products = ProductRepository(app, api)

    var lookup: Lookup by mutableStateOf(Lookup.Loading)
        private set

    private val weightStore = WeightStore(app)
    private val mealStore = MealStore(app)
    private val waterStore = com.example.khuraak.data.WaterStore(app)
    private val supplementStore = com.example.khuraak.data.SupplementStore(app)
    private val reminderStore = com.example.khuraak.data.ReminderStore(app)
    private val recipeLibrary = com.example.khuraak.data.RecipeRepository(app)
    private val recipeAi = com.example.khuraak.data.RecipeAi(api)

    var profile: UserProfile? by mutableStateOf(profileStore.load())
        private set
    /** Maintenance learned from the weight trend (null = formula). */
    var maintenanceOverride: Int? by mutableStateOf(profileStore.maintenanceOverride())
        private set
    val targets: Targets? get() = profile?.let { TargetCalculator.compute(it, maintenanceOverride) }
    val formulaMaintenance: Int? get() = profile?.let { TargetCalculator.compute(it).maintenanceKcal }

    var weighIns: List<WeighIn> by mutableStateOf(weightStore.all())
        private set
    val trend: List<TrendPoint> get() = Adaptive.trend(weighIns)

    var date: LocalDate by mutableStateOf(LocalDate.now())
        private set
    var entries: List<LogEntry> by mutableStateOf(logStore.load(date))
        private set
    /** Yesterday's log, for "Same as yesterday". */
    var yesterday: List<LogEntry> by mutableStateOf(logStore.load(date.minusDays(1)))
        private set
    var savedMeals: List<SavedMeal> by mutableStateOf(mealStore.all())
        private set
    val eaten: Nutrients get() = entries.fold(Nutrients()) { acc, e -> acc + e.nutrients }

    private var welcomeState: OnboardingState? = null
    var screen: Screen by mutableStateOf(
        if (profile != null) Screen.Today else Screen.Onboarding(OnboardingState(null), editing = false)
    )
        private set

    // ---------- account state ----------
    val syncConfigured: Boolean = SupabaseConfig.isConfigured
    var signedInEmail: String? by mutableStateOf(api.session?.let { it.email ?: "your Google account" })
        private set
    val signedIn: Boolean get() = signedInEmail != null
    var authBusy by mutableStateOf(false)
        private set
    var authError: String? by mutableStateOf(null)
        private set
    var codeSentTo: String? by mutableStateOf(null)
        private set
    var syncError: String? by mutableStateOf(null)
        private set

    init {
        syncNow()
    }

    // ---------- navigation ----------

    fun finishOnboarding(p: UserProfile) {
        profileStore.save(p)
        profile = p
        if (weighIns.none { it.date == LocalDate.now() }) {
            weightStore.put(LocalDate.now(), p.weightKg)
            weighIns = weightStore.all()
        }
        screen = if ((screen as? Screen.Onboarding)?.editing == true) Screen.Targets else Screen.Today
        launchIo { sync.pushProfile(p) }
    }

    fun editProfile() {
        screen = Screen.Onboarding(OnboardingState(profile), editing = true)
    }

    fun cancelEdit() { screen = Screen.Targets }
    fun showTargets() { screen = Screen.Targets }
    fun showToday() { refreshDay(); screen = Screen.Today }
    fun openAddFood(slot: MealSlot) { screen = Screen.AddFood(slot) }
    fun showProgress() { screen = Screen.Progress }

    fun openAccount() {
        welcomeState = (screen as? Screen.Onboarding)?.state
        authError = null
        screen = Screen.Account
    }

    fun closeAccount() {
        screen = when {
            profile != null -> Screen.Today
            else -> Screen.Onboarding(welcomeState ?: OnboardingState(null), editing = false)
        }
    }

    // ---------- food log ----------

    /** A new day starts with an empty log, even if the app stayed open overnight. */
    fun refreshDay() {
        val today = LocalDate.now()
        if (today != date) {
            date = today
            entries = logStore.load(today)
            yesterday = logStore.load(today.minusDays(1))
            waterMl = waterStore.get(today)
            supplementsTaken = supplementStore.taken(today)
            syncNow()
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
        logStore.markDirty(date)
        logStore.markRecent(dish.id)
        screen = Screen.Today
        syncNow()
    }

    // ---------- cart scorer ----------

    /** The cart being checked. Starts empty and resets when the Cart screen is closed. */
    var cart: List<CartItem> by mutableStateOf(emptyList())
        private set
    /** Message after adding: what was found, what wasn't, or an error. */
    var cartNote: String? by mutableStateOf(null)
        private set
    var cartBusy: Boolean by mutableStateOf(false)
        private set

    // ---------- recipe chat ----------

    var chat: List<com.example.khuraak.domain.ChatMessage> by mutableStateOf(emptyList())
        private set
    private var chatId = 0L
    private val shownRecipes = mutableSetOf<String>()

    fun showChat() {
        if (chat.isEmpty()) {
            chat = listOf(com.example.khuraak.domain.ChatMessage.Bot(++chatId,
                "Craving something? Tell me what you feel like eating (chatpata, meetha, crunchy, thanda, " +
                    "high protein…) and I'll suggest a healthy recipe that fits your ${profile?.goal?.label?.lowercase() ?: "goal"}."))
        }
        screen = Screen.Chat
    }

    private fun kcalLeft(): Int? = targets?.let { it.calorieTarget - eaten.kcal.roundToInt() }
    private fun proteinLeft(): Int? = targets?.let { (it.proteinG - eaten.proteinG.roundToInt()).coerceAtLeast(0) }

    fun sendChat(text: String) {
        val q = text.trim()
        val p = profile ?: return
        if (q.isEmpty()) return
        refreshDay()
        chat = chat + com.example.khuraak.domain.ChatMessage.User(++chatId, q)
        val r = com.example.khuraak.domain.RecipeChat.reply(q, recipeLibrary.recipes, p.diet, p.goal, kcalLeft(),
            proteinLeft(), shown = shownRecipes)
        if (r.needsAi) {
            askAi(q, r.text)
        } else {
            shownRecipes += r.suggestions.map { it.recipe.id }
            chat = chat + com.example.khuraak.domain.ChatMessage.Bot(++chatId, r.text, r.suggestions, askAiQuery = q)
        }
    }

    /** Ask the AI (the library had nothing, or the user tapped "Ask AI instead"). */
    fun askAi(query: String, intro: String = "Asking the AI for a recipe that fits your goal…") {
        val p = profile ?: return
        val id = ++chatId
        chat = chat + com.example.khuraak.domain.ChatMessage.Bot(id, intro, loading = true)
        val left = kcalLeft(); val prot = proteinLeft()
        viewModelScope.launch {
            val answer = withContext(Dispatchers.IO) { recipeAi.ask(query, p.diet, p.goal, left, prot) }
            val reply = when (answer) {
                is com.example.khuraak.data.AiAnswer.Recipes -> {
                    val s = answer.recipes.filter { it.allowedFor(p.diet) }
                        .map { com.example.khuraak.domain.RecipeChat.explain(it, p.goal, left, prot) }
                    com.example.khuraak.domain.ChatMessage.Bot(id,
                        answer.message.ifBlank { if (s.isEmpty()) "I couldn't come up with a healthy recipe for that." else "Here's an idea:" },
                        s, fromAi = true)
                }
                is com.example.khuraak.data.AiAnswer.Failed -> {
                    // Fall back to the closest library ideas so the user still gets something.
                    val lib = com.example.khuraak.domain.RecipeChat.reply("", recipeLibrary.recipes, p.diet, p.goal, left, prot,
                        shown = shownRecipes)
                    shownRecipes += lib.suggestions.map { it.recipe.id }
                    com.example.khuraak.domain.ChatMessage.Bot(id, answer.message + " Meanwhile, some healthy picks from my library:",
                        lib.suggestions)
                }
            }
            chat = chat.map { if (it.id == id) reply else it }
        }
    }

    /** Log a suggested recipe under the meal that fits the time of day. */
    fun logRecipe(s: com.example.khuraak.domain.RecipeSuggestion) {
        refreshDay()
        val slot = com.example.khuraak.domain.ChatSlots.forHour(java.time.LocalTime.now().hour)
        val grams = s.recipe.ingredients.sumOf { it.grams } * s.servings
        val entry = LogEntry(UUID.randomUUID().toString(), slot, "rc:${s.recipe.id}", s.recipe.name, s.servings,
            "serving", grams, OilLevel.NORMAL, s.nutrients)
        entries = entries + entry
        logStore.save(date, entries)
        logStore.markDirty(date)
        syncNow()
        chat = chat + com.example.khuraak.domain.ChatMessage.Bot(++chatId,
            "Added ${s.recipe.name} to ${slot.label.lowercase()}. Tap it on Today to change the amount or meal.")
    }

    fun clearChat() { chat = emptyList(); shownRecipes.clear(); showChat() }

    // ---------- reminders ----------

    var reminders: com.example.khuraak.domain.ReminderSettings by mutableStateOf(reminderStore.load())
        private set
    var reminderCard: Boolean by mutableStateOf(!reminderStore.configured())
        private set

    fun showReminders() {
        reminderStore.dismissCard(); reminderCard = false
        screen = Screen.Reminders
    }

    fun dismissReminderCard() { reminderStore.dismissCard(); reminderCard = false }

    fun saveReminders(s: com.example.khuraak.domain.ReminderSettings) {
        reminders = s
        reminderStore.save(s)
        com.example.khuraak.reminders.ReminderScheduler.reschedule(getApplication<Application>())
    }

    /** Set by the weigh-in reminder: Today opens the weight box once. */
    var askWeight: Boolean by mutableStateOf(false)
        private set

    fun weightAsked() { askWeight = false }

    /** Tapped a reminder notification: go to that meal's Add food, or Today's weight box for the weigh-in. */
    fun openFromReminder(kind: String) {
        if (profile == null) return
        refreshDay()
        val k = runCatching { com.example.khuraak.domain.ReminderKind.valueOf(kind) }.getOrNull() ?: return
        val slot = k.slot
        when {
            slot != null -> screen = Screen.AddFood(slot)
            k == com.example.khuraak.domain.ReminderKind.WEIGH_IN -> { screen = Screen.Today; askWeight = true }
            else -> screen = Screen.Today          // supplements: tick them on Today
        }
    }

    fun showCart() { cartNote = null; refreshOverlay(); screen = Screen.Cart }

    /** Cart bubble inside grocery apps: consent given in Khuraak and service on in Settings. */
    var overlayConsent: Boolean by mutableStateOf(com.example.khuraak.overlay.OverlayConsent.given(getApplication<Application>()))
        private set
    var overlayEnabled: Boolean by mutableStateOf(false)
        private set
    /** The cart bubble exists only in the "full" version of the app. */
    val overlayAvailable: Boolean = com.example.khuraak.overlay.OverlayConsent.available(getApplication<Application>())

    fun refreshOverlay() {
        overlayConsent = com.example.khuraak.overlay.OverlayConsent.given(getApplication<Application>())
        overlayEnabled = com.example.khuraak.overlay.OverlayConsent.serviceEnabled(getApplication<Application>())
    }

    /** After the user agrees to the explanation: remember it and open Accessibility settings. */
    fun agreeToOverlay() {
        com.example.khuraak.overlay.OverlayConsent.setGiven(getApplication<Application>(), true)
        overlayConsent = true
        com.example.khuraak.overlay.OverlayConsent.openSettings(getApplication<Application>())
    }

    fun bubbleReport(): String = com.example.khuraak.overlay.BubbleDiagnostics.report(
        getApplication<Application>(), overlayConsent, overlayEnabled)

    fun openOverlaySettings() = com.example.khuraak.overlay.OverlayConsent.openSettings(getApplication<Application>())

    /** Notes on what this cart means for today, from today's log. */
    val cartToday: List<String>
        get() {
            val p = profile ?: return emptyList()
            val t = targets ?: return emptyList()
            return com.example.khuraak.domain.CartToday.tips(cart,
                com.example.khuraak.domain.TodayStatus(t.calorieTarget - eaten.kcal.roundToInt(),
                    t.proteinG - eaten.proteinG.roundToInt(), t.calorieTarget), p.diet)
        }

    val cartScore: CartScore?
        get() {
            val p = profile ?: return null
            val t = targets ?: return null
            return CartScorer.score(cart, t, p.goal, p.diet)
        }

    private fun updateCart(items: List<CartItem>) {
        cart = items
    }

    /** Each cart check starts fresh: leaving the Cart screen empties it. */
    fun closeCart() {
        cart = emptyList()
        cartNote = null
        screen = Screen.Today
    }

    /** Typed item like "paneer 200g" or "lays". Returns false if the type isn't known. */
    fun addTypedToCart(text: String): Boolean {
        val item = CartReader.item(UUID.randomUUID().toString(), text, CartSource.TYPED) ?: run {
            cartNote = "Couldn't tell what \"${text.trim()}\" is. Try a simple name like \"chips\", \"paneer 200 g\" or \"coke 750 ml\"."
            return false
        }
        updateCart(cart + item)
        cartNote = null
        return true
    }

    fun addScreenshotToCart(lines: List<OcrLine>) {
        val (read, unknown) = CartReader.fromScreenshot(lines) { UUID.randomUUID().toString() }
        // Uploading the same screenshot twice (or two overlapping ones) shouldn't double items.
        val have = cart.map { it.name.lowercase() }.toSet()
        val items = read.filter { it.name.lowercase() !in have }
        updateCart(cart + items)
        cartNote = when {
            read.isEmpty() -> "Couldn't find cart items in that image. Use a screenshot of the cart page, or add items by typing."
            items.isEmpty() -> "Those items are already in your cart."
            unknown.isEmpty() -> "Added ${items.size} items. Check the counts and sizes."
            else -> "Added ${items.size} items. Not recognised: ${unknown.joinToString(", ")}. Type those in if they're food."
        }
    }

    fun cartError(message: String) { cartNote = message }

    fun addBarcodeToCart(barcode: String) {
        cartBusy = true
        viewModelScope.launch {
            val product = withContext(Dispatchers.IO) {
                try { products.lookup(barcode) } catch (e: IOException) { null }
            }
            cartBusy = false
            if (product == null) {
                cartNote = "That barcode isn't in our database yet. Type the item instead (e.g. \"biscuits 200 g\")."
            } else {
                updateCart(cart + CartReader.fromProduct(UUID.randomUUID().toString(), product))
                cartNote = "Added ${product.displayName} with its label values."
            }
        }
    }

    fun changeCartCount(id: String, delta: Int) {
        updateCart(cart.mapNotNull { if (it.id != id) it else it.copy(count = it.count + delta).takeIf { c -> c.count > 0 } })
    }

    fun correctCartItem(id: String, packG: Double, kcalPer100: Double, proteinPer100: Double, sugarPer100: Double?) {
        updateCart(cart.map { if (it.id == id) it.withLabel(packG, kcalPer100, proteinPer100, sugarPer100) else it })
    }

    fun removeFromCart(id: String) = updateCart(cart.filterNot { it.id == id })

    fun clearCart() { updateCart(emptyList()); cartNote = null }

    // ---------- weekly report ----------

    fun weekReport(weekStart: LocalDate): com.example.khuraak.domain.WeekReport? {
        val p = profile ?: return null
        val t = targets ?: return null
        val r = WeeklyReports.build(weekStart, logStore.dailyIntakes(weekStart.plusDays(6), 6), trend,
            t.calorieTarget, t.proteinG, p.goal, LocalDate.now())
        val daily = stack.filter { !it.hasCalories }
        return r.copy(supplements = daily.map {
            it.name to com.example.khuraak.domain.Supplements.daysInWeek(it.id, { d -> supplementStore.taken(d) }, weekStart)
        })
    }

    /** Last week's report for the Today card: Monday and Tuesday, until opened. */
    fun lastWeekCard(): com.example.khuraak.domain.WeekReport? {
        val today = LocalDate.now()
        if (today.dayOfWeek.value > 2) return null
        val start = WeeklyReports.lastWeekStart(today)
        if (logStore.reportSeen(start)) return null
        return weekReport(start)?.takeIf { it.daysLogged > 0 }
    }

    fun openWeekReport(weekStart: LocalDate, fromToday: Boolean = false) {
        logStore.markReportSeen(weekStart)
        screen = Screen.WeekReport(weekStart, fromToday)
    }

    // ---------- voice logging ----------

    fun parseVoice(heard: List<String>): com.example.khuraak.domain.VoiceResult? =
        com.example.khuraak.domain.VoiceParser.best(heard, dishesFor(""), logStore.recentDishIds())

    fun addVoiceItems(slot: MealSlot, items: List<com.example.khuraak.domain.VoiceItem>) {
        addItems(slot, items.map { v ->
            val grams = v.grams ?: gramsFor(v.dish, v.quantity)
            com.example.khuraak.domain.MealItem(
                v.dish.id, v.dish.name, if (v.grams != null) grams else v.quantity,
                if (v.grams != null) "g" else v.dish.unit, grams, OilLevel.NORMAL,
                Portion.nutrients(v.dish, grams, OilLevel.NORMAL),
            )
        })
        screen = Screen.Today
    }

    // ---------- repeat meals ----------

    fun copyYesterday(slot: MealSlot) = addItems(slot, Repeat.toItems(yesterday.filter { it.slot == slot }))

    fun addSavedMeal(slot: MealSlot, meal: SavedMeal) {
        addItems(slot, meal.items)
        screen = Screen.Today
    }

    /** Save what's logged in [slot] today as a reusable meal. */
    fun saveMeal(slot: MealSlot, name: String) {
        val items = Repeat.toItems(entries.filter { it.slot == slot })
        if (items.isEmpty()) return
        mealStore.save(SavedMeal(UUID.randomUUID().toString(), name.trim().ifBlank { Repeat.defaultName(slot) }, items))
        savedMeals = mealStore.all()
        syncNow()
    }

    fun deleteMeal(id: String) {
        mealStore.delete(id)
        savedMeals = mealStore.all()
        syncNow()
    }

    /**
     * My meals and water sync on their own, so a server without those tables yet (migrations 006, 007)
     * doesn't break the rest. Offline: changes stay queued on the phone and upload next time.
     */
    private fun syncMeals() {
        try { sync.pushMeals(mealStore); sync.pullMeals(mealStore) } catch (e: IOException) {}
        try { sync.pushWater(waterStore); sync.pullWater(waterStore) } catch (e: IOException) {}
    }

    // ---------- supplements ----------

    var stack: List<com.example.khuraak.domain.StackItem> by mutableStateOf(supplementStore.stack())
        private set
    var supplementsTaken: Set<String> by mutableStateOf(supplementStore.taken(LocalDate.now()))
        private set
    var supplementPrompt: Boolean by mutableStateOf(!supplementStore.setUp())
        private set

    fun showSupplements() {
        supplementStore.dismissPrompt(); supplementPrompt = false
        screen = Screen.Supplements
    }

    fun dismissSupplementPrompt() { supplementStore.dismissPrompt(); supplementPrompt = false }

    fun saveStack(items: List<com.example.khuraak.domain.StackItem>) {
        stack = items
        supplementStore.saveStack(items)
    }

    /** Streak of days in a row for a daily supplement. */
    fun supplementStreak(id: String): Int =
        com.example.khuraak.domain.Supplements.streak(id, { supplementStore.taken(it) }, LocalDate.now())

    fun toggleSupplement(id: String) {
        refreshDay()
        val on = id !in supplementsTaken
        supplementStore.setTaken(date, id, on)
        supplementsTaken = supplementStore.taken(date)
    }

    /** Servings of a caloric supplement logged today. */
    fun servingsToday(item: com.example.khuraak.domain.StackItem): Double =
        com.example.khuraak.domain.Supplements.servingsToday(item, entries)

    /** One scoop of whey / gainer: logged as food so it counts toward today's calories and protein. */
    fun addServing(item: com.example.khuraak.domain.StackItem) {
        refreshDay()
        if (!item.hasCalories) return
        val slot = com.example.khuraak.domain.ChatSlots.forHour(java.time.LocalTime.now().hour)
        entries = entries + com.example.khuraak.domain.Supplements.entry(item, 1.0, slot, UUID.randomUUID().toString())
        logStore.save(date, entries)
        logStore.markDirty(date)
        syncNow()
    }

    /** Undo the last scoop logged today. */
    fun removeServing(item: com.example.khuraak.domain.StackItem) {
        val last = entries.lastOrNull { it.dishId == item.dishId } ?: return
        removeEntry(last.id)
    }

    // ---------- water ----------

    var waterMl: Int by mutableStateOf(waterStore.get(LocalDate.now()))
        private set
    var waterCustomGoal: Int? by mutableStateOf(waterStore.customGoal())
        private set
    val waterSuggestedMl: Int? get() = profile?.let { com.example.khuraak.domain.Water.goalMl(it) }
    val waterGoalMl: Int? get() = waterCustomGoal ?: waterSuggestedMl

    /** null = go back to the suggested goal. */
    fun setWaterGoal(ml: Int?) {
        waterCustomGoal = ml
        waterStore.setCustomGoal(ml)
    }

    fun addWater(ml: Int) {
        refreshDay()
        waterMl = (waterMl + ml).coerceIn(0, 10000)
        waterStore.set(date, waterMl)
        syncNow()
    }

    private fun addItems(slot: MealSlot, items: List<com.example.khuraak.domain.MealItem>) {
        refreshDay()
        if (items.isEmpty()) return
        entries = entries + Repeat.toEntries(items, slot) { UUID.randomUUID().toString() }
        logStore.save(date, entries)
        logStore.markDirty(date)
        items.forEach { logStore.markRecent(it.dishId) }
        syncNow()
    }

    /** The dish a logged item came from; falls back to the item's own values if the dish is gone. */
    fun dishFor(e: LogEntry): Dish = dishes.dishes.firstOrNull { it.id == e.dishId }
        ?: products.saved().firstOrNull { it.dishId == e.dishId }?.toDish()
        ?: com.example.khuraak.domain.EntryEdit.fallbackDish(e)

    /** Change a logged item's amount, oil or meal. Same id, so sync updates the existing row. */
    fun updateEntry(id: String, quantity: Double, unit: String, grams: Double, oil: OilLevel, slot: MealSlot?) {
        val old = entries.firstOrNull { it.id == id } ?: return
        val updated = com.example.khuraak.domain.EntryEdit.edit(old, dishFor(old), quantity, unit, grams, oil, slot ?: old.slot)
        entries = entries.map { if (it.id == id) updated else it }
        logStore.save(date, entries)
        logStore.markDirty(date)
        syncNow()
    }

    fun removeEntry(id: String) {
        val removed = entries.firstOrNull { it.id == id } ?: return
        entries = entries.filterNot { it.id == id }
        logStore.save(date, entries)
        logStore.markDeleted(date, removed)
        syncNow()
    }

    /** Dishes the user can eat (diet filter), recently used first. */
    fun dishesFor(query: String): List<Dish> {
        val diet = profile?.diet
        val all = dishes.dishes + products.saved().map { it.toDish() }
        val allowed = all.filter { diet == null || it.allowedFor(diet) }.filter { it.matches(query) }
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

    // ---------- weight and adaptive maintenance ----------

    fun logWeight(kg: Double, date: LocalDate = LocalDate.now()) {
        weightStore.put(date, kg)
        weighIns = weightStore.all()
        // Latest weight drives protein and the formula estimate
        profile?.let { p -> profile = p.copy(weightKg = kg).also { profileStore.save(it) } }
        launchIo { sync.pushWeights(weightStore); profile?.let { sync.pushProfile(it) } }
    }

    fun removeWeighIn(date: LocalDate) {
        weightStore.remove(date)
        weighIns = weightStore.all()
        launchIo { sync.pushWeights(weightStore) }
    }

    fun lastDaysIntake(days: Long): List<DayIntake> = logStore.dailyIntakes(LocalDate.now(), days)

    fun checkIn(): Suggestion? {
        val t = targets ?: return null
        return Adaptive.suggestion(weighIns, lastDaysIntake(Adaptive.WINDOW_DAYS), t.maintenanceKcal,
            t.calorieTarget, LocalDate.now())
    }

    val losingTooFast: Boolean get() = Adaptive.losingTooFast(trend, LocalDate.now())

    fun applyMaintenance(kcal: Int?) {
        maintenanceOverride = kcal
        profileStore.saveMaintenanceOverride(kcal)
        val t = targets ?: return
        launchIo { sync.pushMaintenance(kcal, t.calorieTarget, t.proteinG) }
    }

    // ---------- barcode products ----------

    fun openProductScan(slot: MealSlot, barcode: String) {
        screen = Screen.ProductScan(slot, barcode)
        retryLookup(barcode)
    }

    fun retryLookup(barcode: String) {
        lookup = Lookup.Loading
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    products.lookup(barcode)?.let { Lookup.Found(it) } ?: Lookup.NotFound
                } catch (e: IOException) {
                    Lookup.Failed("Couldn't look this up. Check your internet, or enter it from the label.")
                }
            }
            if ((screen as? Screen.ProductScan)?.barcode == barcode) lookup = result
        }
    }

    /** User typed the label values (new product, or correcting a wrong one). */
    fun saveLabelProduct(product: Product) {
        products.save(product)
        lookup = Lookup.Found(product)
        launchIo { products.submitQuietly(product) }
    }

    fun productVerdict(product: Product, grams: Double): Verdict? =
        targets?.let { ProductRules.verdict(product, grams, eaten, it) }

    fun addProduct(slot: MealSlot, product: Product, quantity: Double, unit: String, grams: Double) =
        addEntry(slot, product.toDish(), quantity, unit, grams, OilLevel.NORMAL)

    // ---------- sign-in and sync ----------

    fun signInWithGoogle(idToken: String, rawNonce: String) =
        signIn { api.signInWithGoogle(idToken, rawNonce) }

    fun sendEmailCode(email: String) {
        authBusy = true
        authError = null
        viewModelScope.launch {
            val err = withContext(Dispatchers.IO) { errorOf { api.sendEmailCode(email.trim()) } }
            authBusy = false
            if (err == null) codeSentTo = email.trim() else authError = err
        }
    }

    fun verifyEmailCode(code: String) {
        val email = codeSentTo ?: return
        signIn { api.verifyEmailCode(email, code.trim()) }
    }

    fun changeEmail() { codeSentTo = null; authError = null }

    fun googleSignInFailed(message: String?) { authError = message }

    fun signOut() {
        launchIo { api.signOut() }
        signedInEmail = null
        codeSentTo = null
    }

    /** Upload queued changes, then download today's log (so other devices' entries appear). */
    fun syncNow() {
        if (api.session == null) return
        viewModelScope.launch {
            val day = date
            var merged: List<LogEntry>? = null
            val err = withContext(Dispatchers.IO) {
                sync.trySync {
                    sync.pushPending(); merged = sync.pullDay(day)
                    sync.pushWeights(weightStore); sync.pullWeights(weightStore)
                }.also { syncMeals() }
            }
            merged?.let { if (day == date) entries = it }
            weighIns = weightStore.all()
            savedMeals = mealStore.all()
            waterMl = waterStore.get(date)
            syncError = err
            if (api.session == null) signedInEmail = null   // session expired on the server
        }
    }

    private fun signIn(call: () -> Unit) {
        authBusy = true
        authError = null
        viewModelScope.launch {
            val day = date
            val local = profile
            var remote: UserProfile? = null
            var merged: List<LogEntry>? = null
            var remoteMaintenance: Int? = null
            val err = withContext(Dispatchers.IO) {
                errorOf {
                    call()
                    remote = sync.pullProfile()
                    if (local != null) sync.pushProfile(local)   // this phone's latest details win
                    sync.queueAllLocalDays()
                    sync.pushPending()
                    merged = sync.pullDay(day)
                    sync.pushWeights(weightStore)
                    sync.pullWeights(weightStore)
                    remoteMaintenance = sync.pullMaintenance()
                    mealStore.markAllDirty()
                    syncMeals()
                }
            }
            authBusy = false
            if (err != null && api.session == null) {
                authError = err
                return@launch
            }
            signedInEmail = api.session?.let { it.email ?: "your Google account" }
            codeSentTo = null
            syncError = err
            val restored = remote
            if (profile == null && restored != null) {
                profileStore.save(restored)
                profile = restored
            }
            merged?.let { if (day == date) entries = it }
            weighIns = weightStore.all()
            savedMeals = mealStore.all()
            waterMl = waterStore.get(date)
            if (maintenanceOverride == null && remoteMaintenance != null) {
                maintenanceOverride = remoteMaintenance
                profileStore.saveMaintenanceOverride(remoteMaintenance)
            }
            if (profile != null) screen = Screen.Today
        }
    }

    private fun launchIo(work: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { sync.trySync(work) }
    }

    private fun errorOf(work: () -> Unit): String? = try {
        work(); null
    } catch (e: IOException) {
        e.message?.takeIf { it.isNotBlank() && e is com.example.khuraak.data.ApiException }
            ?: "Couldn't reach the server. Check your internet and try again."
    } catch (e: RuntimeException) {
        e.message ?: "Something went wrong"
    }
}
