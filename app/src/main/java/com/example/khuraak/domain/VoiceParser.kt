package com.example.khuraak.domain

/** One thing the user said they ate. Either a count of the dish's unit, or grams. */
data class VoiceItem(
    val dish: Dish,
    val quantity: Double,
    val grams: Double? = null,
    /** True when a loose word ("dal", "sabzi") was matched to a default dish. */
    val guessed: Boolean = false,
)

data class VoiceResult(val heard: String, val items: List<VoiceItem>, val unmatched: List<String>)

/**
 * Turns Hinglish speech like "do roti aur ek katori dal" into log items.
 * Pure Kotlin so it can be unit tested; the app passes the diet-filtered dish list.
 */
object VoiceParser {
    private val NUMBERS = mapOf(
        "a" to 1.0, "an" to 1.0, "one" to 1.0, "ek" to 1.0, "single" to 1.0,
        "two" to 2.0, "do" to 2.0, "to" to 2.0, "three" to 3.0, "teen" to 3.0, "tin" to 3.0,
        "four" to 4.0, "char" to 4.0, "chaar" to 4.0, "five" to 5.0, "paanch" to 5.0, "panch" to 5.0,
        "six" to 6.0, "chhe" to 6.0, "che" to 6.0, "seven" to 7.0, "saat" to 7.0, "eight" to 8.0, "aath" to 8.0,
        "half" to 0.5, "aadha" to 0.5, "adha" to 0.5, "aadhi" to 0.5, "adhi" to 0.5,
        "dedh" to 1.5, "dhai" to 2.5, "dhaai" to 2.5, "dhaee" to 2.5,
    )
    private val UNITS = setOf("katori", "katoris", "katori's", "bowl", "bowls", "plate", "plates", "glass", "glasses",
        "cup", "cups", "piece", "pieces", "pcs", "spoon", "spoons", "chammach", "tablespoon", "handful", "mutthi")
    private val GRAMS = setOf("g", "gm", "gms", "gram", "grams", "gramme")
    private val FILLER = setOf("aur", "and", "plus", "also", "bhi", "then", "phir", "khaya", "khayi", "khaye", "kha",
        "liya", "li", "liye", "piya", "pi", "maine", "mene", "i", "had", "ate", "eaten", "drank", "of", "ki", "ka", "ke",
        "the", "some", "thoda", "thodi", "with", "saath", "sath", "nashta", "lunch", "dinner", "breakfast", "me", "mein")

    /** Loose words people say, mapped to the most typical dish (by name). */
    private val DEFAULTS = mapOf(
        "dal" to "Arhar dal tadka", "daal" to "Arhar dal tadka", "sabzi" to "Mix veg", "sabji" to "Mix veg",
        "rice" to "Plain rice", "egg" to "Boiled egg", "eggs" to "Boiled egg", "ande" to "Boiled egg", "anday" to "Boiled egg",
        "milk" to "Toned milk", "paratha" to "Plain paratha", "chicken" to "Chicken curry",
        "paneer" to "Raw paneer", "coffee" to "Coffee with milk", "biryani" to "Veg biryani",
        "oats" to "Milk oats", "banana" to "Banana shake", "raita" to "Kheera raita", "halwa" to "Suji halwa",
    )

    fun parse(text: String, dishes: List<Dish>, recentIds: List<String> = emptyList()): VoiceResult {
        val tokens = tokenize(text)
        val phrases = phraseIndex(dishes)
        val maxLen = phrases.keys.maxOfOrNull { it.size } ?: 1
        val items = mutableListOf<VoiceItem>()
        val unmatched = mutableListOf<String>()
        var qty: Double? = null
        var grams: Double? = null
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            val num = t.toDoubleOrNull() ?: NUMBERS[t].takeIf { t !in setOf("a", "an", "to") || i + 1 < tokens.size }
            if (num != null && !(t == "do" && phraseAt(tokens, i, phrases, maxLen) != null)) {
                if (i + 1 < tokens.size && tokens[i + 1] in GRAMS && t.toDoubleOrNull() != null) {
                    grams = num; i += 2; continue
                }
                qty = if (qty != null && t in setOf("half", "aadha", "adha")) qty + 0.5 else num
                i++; continue
            }
            if (t in UNITS || t in GRAMS || t in FILLER) { i++; continue }

            val hit = phraseAt(tokens, i, phrases, maxLen)
            if (hit != null) {
                items += VoiceItem(hit.second, qty ?: 1.0, grams)
                qty = null; grams = null; i += hit.first; continue
            }
            val loose = looseMatch(t, dishes, recentIds)
            if (loose != null) {
                items += VoiceItem(loose, qty ?: 1.0, grams, guessed = true)
                qty = null; grams = null
            } else {
                unmatched += t
            }
            i++
        }
        return VoiceResult(text, items, unmatched)
    }

    /** Picks the best of several recognition alternatives: most dishes found, fewest unknown words. */
    fun best(alternatives: List<String>, dishes: List<Dish>, recentIds: List<String> = emptyList()): VoiceResult? =
        alternatives.map { parse(it, dishes, recentIds) }
            .maxWithOrNull(compareBy<VoiceResult>({ r -> r.items.count { !it.guessed } }, { it.items.size },
                { -it.unmatched.size }))

    internal fun tokenize(text: String): List<String> =
        text.lowercase().replace(Regex("(\\d)([a-z])"), "$1 $2")
            .replace(Regex("[^a-z0-9.\\s]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() && it != "." }

    /** Applied to both dish names and speech, so forms only need to agree, not be correct words. */
    private fun normalize(word: String): String = when {
        word.length > 5 && word.endsWith("iyan") -> word.dropLast(3)          // rotiyan -> roti
        word.length > 3 && word.endsWith("e") && !word.endsWith("ee") -> word.dropLast(1) + "a"  // samose -> samosa
        word.length > 4 && word.endsWith("es") && !word.endsWith("ses") -> word.dropLast(2)
        word.length > 3 && word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    private fun phraseIndex(dishes: List<Dish>): Map<List<String>, Dish> {
        val index = LinkedHashMap<List<String>, Dish>()
        for (d in dishes) {
            for (name in listOf(d.name) + d.aliases) {
                val key = tokenize(name).map(::normalize)
                if (key.isNotEmpty()) index.putIfAbsent(key, d)
            }
        }
        return index
    }

    /** Longest dish name or alias starting at [start]: (tokens used, dish). */
    private fun phraseAt(tokens: List<String>, start: Int, index: Map<List<String>, Dish>, maxLen: Int): Pair<Int, Dish>? {
        for (len in minOf(maxLen, tokens.size - start) downTo 1) {
            val key = tokens.subList(start, start + len).map(::normalize)
            index[key]?.let { return len to it }
        }
        return null
    }

    private fun looseMatch(word: String, dishes: List<Dish>, recentIds: List<String>): Dish? {
        val w = normalize(word)
        if (w.length < 3) return null
        val candidates = dishes.filter { d ->
            (listOf(d.name) + d.aliases).any { n -> tokenize(n).map(::normalize).contains(w) }
        }
        val default = DEFAULTS[word] ?: DEFAULTS[w]
        if (candidates.isEmpty()) return default?.let { name -> dishes.firstOrNull { it.name == name } }
        recentIds.firstNotNullOfOrNull { id -> candidates.firstOrNull { it.id == id } }?.let { return it }
        default?.let { name -> candidates.firstOrNull { it.name == name } }?.let { return it }
        return candidates.minByOrNull { it.name.length }
    }
}
