package com.example.khuraak.domain

import kotlin.math.roundToInt

data class RecipeIngredient(val name: String, val grams: Double)

/** A healthy recipe: ingredients only (raw grams per serving), with nutrition per serving. */
data class Recipe(
    val id: String,
    val name: String,
    val serving: String,
    val ingredients: List<RecipeIngredient>,
    val extras: List<String>,
    val tags: Set<String>,
    val tip: String,
    val diet: String,           // "veg", "egg" or "nonveg"
    val jain: Boolean,
    val nutrition: Nutrients,
    /** "library" (Khuraak's own) or "ai" (made up by the AI from Khuraak's ingredient table). */
    val source: String = "library",
) {
    fun allowedFor(d: DietType): Boolean = when (d) {
        DietType.VEG -> diet == "veg"
        DietType.JAIN -> diet == "veg" && jain
        DietType.EGG -> diet != "nonveg"
        DietType.NON_VEG -> true
    }

    val proteinPer100Kcal: Double get() = if (nutrition.kcal > 0) nutrition.proteinG / nutrition.kcal * 100 else 0.0
}

data class RecipeSuggestion(val recipe: Recipe, val servings: Double, val why: String) {
    val nutrients: Nutrients get() = recipe.nutrition * servings
}

data class ChatReply(
    val text: String,
    val suggestions: List<RecipeSuggestion>,
    /** True when the library had nothing that fits: ask the AI with [aiQuery]. */
    val needsAi: Boolean = false,
    val aiQuery: String = "",
)

/** What the user is asking for, read from a Hinglish message. */
data class Craving(
    val tags: Set<String>,
    val meal: String?,
    val ingredients: Set<String>,
    val light: Boolean,
    val filling: Boolean,
    val protein: Boolean,
    /** Food words we don't know (e.g. "pizza"): the library likely can't answer. */
    val unknown: List<String>,
)

object RecipeChat {
    private val TAG_WORDS = mapOf(
        "chatpata" to listOf("chatpata", "chatpati", "chatpate", "chaat", "chat", "masaledar", "masala", "zesty"),
        "spicy" to listOf("spicy", "teekha", "tikha", "teekhi", "mirchi", "hot", "spice"),
        "tangy" to listOf("tangy", "khatta", "khatti", "sour", "nimbu", "lemony"),
        "sweet" to listOf("sweet", "meetha", "mitha", "meethi", "dessert", "mithai", "sugar", "sweets"),
        "chocolate" to listOf("chocolate", "choco", "chocolaty", "cocoa", "brownie"),
        "crunchy" to listOf("crunchy", "kurkura", "kurkure", "crispy", "crisp", "munch", "munchies", "chips", "namkeen"),
        "creamy" to listOf("creamy", "malai", "smooth", "rich"),
        "comfort" to listOf("comfort", "garam", "warm", "soup", "cozy", "ghar", "homely", "hot meal"),
        "refreshing" to listOf("cold", "thanda", "thandi", "refreshing", "chilled", "cool", "summer", "garmi"),
        "savory" to listOf("savory", "savoury", "salty"),
        "no_cook" to listOf("nocook", "raw", "uncooked"),
        "quick" to listOf("quick", "jaldi", "fast", "instant", "easy"),
    )
    private val MEAL_WORDS = mapOf(
        "breakfast" to listOf("breakfast", "nashta", "morning", "subah"),
        "lunch" to listOf("lunch", "dopahar", "afternoon"),
        "dinner" to listOf("dinner", "raat", "night", "tonight"),
        "snack" to listOf("snack", "snacks", "evening", "shaam", "tiffin"),
        "dessert" to listOf("dessert", "after"),
        "drink" to listOf("drink", "shake", "smoothie", "milkshake", "lassi", "juice", "peena", "piyu"),
    )
    /** Hinglish and English food words, mapped to words found in ingredient names. */
    private val INGREDIENT_WORDS = mapOf(
        "paneer" to "paneer", "chana" to "chana", "chole" to "chana", "chickpea" to "chana", "chickpeas" to "chana",
        "egg" to "egg", "eggs" to "egg", "anda" to "egg", "ande" to "egg", "chicken" to "chicken", "murgh" to "chicken",
        "fish" to "fish", "machli" to "fish", "soya" to "soya", "oats" to "oats", "banana" to "banana", "kela" to "banana",
        "apple" to "apple", "seb" to "apple", "corn" to "corn", "bhutta" to "corn", "makka" to "corn",
        "makhana" to "makhana", "peanut" to "groundnut", "peanuts" to "groundnut", "mungfali" to "groundnut",
        "dahi" to "curd", "curd" to "curd", "yogurt" to "curd", "raita" to "curd", "dal" to "dal", "daal" to "dal",
        "moong" to "moong", "sprouts" to "moong", "rajma" to "rajma", "poha" to "poha", "dalia" to "dalia",
        "besan" to "besan", "rice" to "rice", "chawal" to "rice", "roti" to "atta", "paratha" to "atta",
        "khajoor" to "dates", "dates" to "dates", "papaya" to "papaya", "anar" to "pomegranate", "mushroom" to "mushroom",
        "palak" to "spinach", "spinach" to "spinach", "milk" to "milk", "doodh" to "milk", "almond" to "almond",
        "badam" to "almond", "suji" to "semolina", "rava" to "semolina", "papad" to "papad", "khichdi" to "rice",
        "sandwich" to "bread", "bread" to "bread", "salad" to "", "chilla" to "", "cheela" to "", "kheer" to "milk",
        "halwa" to "semolina", "laddoo" to "dates", "ladoo" to "dates", "tikka" to "",
    )
    private val LIGHT = setOf("light", "halka", "halki", "low", "lowcal", "diet", "cut", "fatloss", "lean", "guiltfree")
    private val FILLING = setOf("filling", "heavy", "bhook", "bhukh", "hungry", "bulk", "gain", "big", "pet")
    private val PROTEIN = setOf("protein", "proteiny", "gym", "muscle", "postworkout", "preworkout")
    private val STOP = setOf("kuch", "kuchh", "khana", "khaana", "khane", "hai", "h", "mujhe", "muje", "chahiye", "chaiye",
        "i", "im", "want", "wanna", "something", "some", "craving", "crave", "cravings", "feel", "feeling", "like", "eat",
        "kya", "ho", "sakta", "sakti", "bana", "banao", "banau", "recipe", "recipes", "give", "me", "a", "an", "the",
        "for", "my", "aaj", "abhi", "wala", "wali", "wale", "ka", "ki", "ke", "aur", "and", "with", "without", "se",
        "mein", "me", "karna", "kar", "please", "pls", "plz", "high", "calorie", "calories", "kcal", "healthy", "best",
        "good", "idea", "ideas", "suggest", "suggestion", "option", "options", "today", "now", "mood", "raha", "rahi",
        "hu", "hoon", "hun", "is", "it", "to", "of", "in", "or", "can", "you", "what", "should", "make", "cook",
        "eat", "food", "dish", "item", "too", "very", "bahut", "thoda", "thodi", "nahi", "na", "not", "no", "but",
        "bhi", "toh", "to", "do", "koi", "batao", "bata", "tell", "show", "hey", "hi", "hello", "khuraak", "yaar",
        "bro", "fit", "fitness", "goal", "plan", "under", "below", "less", "more", "than", "within", "around",
        "per", "serving", "bowl", "plate", "glass", "cup", "katori", "home", "ghar", "bina", "pakaye", "cooking",
        "karo", "kariye", "karde", "kardo", "de", "dedo", "dijiye", "batado", "bataiye", "sujhao", "chahte", "chahta",
        "chahti", "lena", "lu", "loon", "khaun", "khau", "khaoon", "khaye", "khaya", "banake", "banaye", "banaun",
        "recommend", "recommendation", "need", "looking", "find", "get", "any", "anything", "else", "other",
        "another", "also", "try", "new", "different", "tasty", "yummy", "delicious", "swad", "swadisht", "mast",
        "achha", "accha", "acha", "badhiya", "which", "help", "lagi", "lag", "laga", "lagta", "kal", "roz",
        "daily", "ek", "one", "two", "after", "before", "workout", "gym", "time", "ready", "minutes", "min", "mins")

    internal fun words(text: String): List<String> =
        text.lowercase().replace("no cook", "nocook").replace("low cal", "lowcal").replace("guilt free", "guiltfree")
            .replace("fat loss", "fatloss").replace("post workout", "postworkout").replace("pre workout", "preworkout")
            .split(Regex("[^a-z]+")).filter { it.isNotEmpty() }

    fun read(text: String): Craving {
        val w = words(text)
        val tags = TAG_WORDS.filter { (_, ws) -> ws.any { it in w } }.keys.toMutableSet()
        if ("chocolate" in tags) tags += "sweet"
        val meal = MEAL_WORDS.entries.firstOrNull { (_, ws) -> ws.any { it in w } }?.key
        val ing = w.mapNotNull { INGREDIENT_WORDS[it] }.filter { it.isNotEmpty() }.toSet()
        val known = TAG_WORDS.values.flatten().toSet() + MEAL_WORDS.values.flatten() + INGREDIENT_WORDS.keys +
            LIGHT + FILLING + PROTEIN + STOP
        val unknown = w.filter { it.length >= 3 && it !in known }.distinct()
        return Craving(tags, meal, ing, w.any { it in LIGHT }, w.any { it in FILLING }, w.any { it in PROTEIN }, unknown)
    }

    /**
     * Picks up to [limit] library recipes for [text]. Diet is a hard filter; craving words, named
     * ingredients, the goal (cut favours light, protein-dense dishes; bulk favours bigger ones) and the
     * calories left today decide the order. When the library can't answer, the reply asks for the AI.
     */
    fun reply(
        text: String,
        library: List<Recipe>,
        diet: DietType,
        goal: Goal,
        kcalLeft: Int?,
        proteinLeft: Int?,
        limit: Int = 3,
        /** Recipes already shown in this chat: pushed down so asking again gives new ideas. */
        shown: Set<String> = emptySet(),
    ): ChatReply {
        val c = read(text)
        val pool = library.filter { it.allowedFor(diet) }
        val asked = c.tags.isNotEmpty() || c.ingredients.isNotEmpty() || c.meal != null || c.light || c.filling || c.protein

        val scored = pool.map { r -> r to score(r, c, goal, kcalLeft) - (if (r.id in shown) 6.0 else 0.0) }
            .sortedByDescending { it.second }
        val matching = scored.filter { (r, _) -> matches(r, c) }

        // Named a food we don't have ("pizza", "momos"), or nothing in the library fits what was asked.
        val namedUnknownFood = c.unknown.isNotEmpty() && c.ingredients.isEmpty()
        val missingIngredient = c.ingredients.isNotEmpty() && matching.none { (r, _) -> hasAll(r, c.ingredients) }
        if (namedUnknownFood || missingIngredient || (asked && matching.isEmpty()) || (!asked && c.unknown.isNotEmpty())) {
            return ChatReply(
                "I don't have a recipe for that in my library yet, so let me ask the AI for one that fits your goal.",
                emptyList(), needsAi = true, aiQuery = text,
            )
        }
        val top = (if (asked) matching else scored).take(limit)
        val suggestions = top.map { (r, _) -> suggest(r, c, goal, kcalLeft, proteinLeft) }
        val intro = when {
            !asked -> "Here are a few healthy picks for your ${goal.label.lowercase()} goal. Tell me a craving " +
                "(chatpata, meetha, crunchy, thanda…) for better ideas."
            goal == Goal.CUT -> "Healthy ${describe(c)} ideas that fit your cut:"
            goal == Goal.BULK -> "Healthy ${describe(c)} ideas that support your bulk:"
            else -> "Healthy ${describe(c)} ideas for you:"
        }
        return ChatReply(intro, suggestions)
    }

    private fun describe(c: Craving): String {
        val t = (c.tags - setOf("quick", "no_cook", "savory")).firstOrNull()
        return listOfNotNull(t?.replace("_", " "), c.meal).joinToString(" ").ifEmpty { "food" }
    }

    private fun hasAll(r: Recipe, ing: Set<String>) =
        ing.all { i -> r.ingredients.any { it.name.lowercase().contains(i) } || r.name.lowercase().contains(i) }

    private fun matches(r: Recipe, c: Craving): Boolean {
        val tagOk = c.tags.isEmpty() || c.tags.any { it in r.tags }
        val ingOk = c.ingredients.isEmpty() || hasAll(r, c.ingredients)
        val mealOk = c.meal == null || c.meal in r.tags || (c.meal == "snack" && "dessert" in r.tags)
        return tagOk && ingOk && mealOk
    }

    private fun score(r: Recipe, c: Craving, goal: Goal, kcalLeft: Int?): Double {
        val kcal = r.nutrition.kcal
        var s = 3.0 * c.tags.count { it in r.tags }
        if (c.ingredients.isNotEmpty() && hasAll(r, c.ingredients)) s += 4
        if (c.meal != null && c.meal in r.tags) s += 1.5
        s += when (goal) {
            Goal.CUT -> 0.6 * r.proteinPer100Kcal - maxOf(0.0, kcal - 300) / 100
            Goal.BULK -> kcal / 150 + r.nutrition.proteinG / 10
            Goal.MAINTAIN -> 0.3 * r.proteinPer100Kcal
        }
        if (c.light) s -= kcal / 100
        if (c.filling) s += kcal / 150
        if (c.protein) s += r.nutrition.proteinG / 5
        if (kcalLeft != null && kcal > kcalLeft + 100) s -= 3
        return s
    }

    /** Why-line and portion for a recipe that didn't come from [reply] (an AI recipe). */
    fun explain(r: Recipe, goal: Goal, kcalLeft: Int?, proteinLeft: Int?): RecipeSuggestion =
        suggest(r, read(""), goal, kcalLeft, proteinLeft)

    private fun suggest(r: Recipe, c: Craving, goal: Goal, kcalLeft: Int?, proteinLeft: Int?): RecipeSuggestion {
        val servings = if (goal == Goal.BULK && !c.light && r.nutrition.kcal < 400) 1.5 else 1.0
        val n = r.nutrition * servings
        val kcal = n.kcal.roundToInt()
        val p = n.proteinG.roundToInt()
        val why = buildString {
            if (servings > 1) append("Make 1.5 servings for your bulk: ")
            append("$kcal kcal, $p g protein")
            when {
                kcalLeft != null && kcal > kcalLeft -> append(". That's more than the $kcalLeft kcal you have left today, so go for a smaller portion")
                goal == Goal.CUT && r.proteinPer100Kcal >= 6 -> append(". High protein for very few calories")
                goal == Goal.CUT && kcal <= 250 -> append(". Light enough for your cut")
                proteinLeft != null && proteinLeft > 0 && p >= 15 -> append(". Covers ${minOf(p, proteinLeft)} g of the $proteinLeft g protein you still need")
            }
            append(".")
        }
        return RecipeSuggestion(r, servings, why)
    }
}
