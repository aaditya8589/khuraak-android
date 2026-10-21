package com.example.khuraak.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CartSource {
    SCANNED, SCREENSHOT, TYPED,
    /** Values corrected by the user from the pack label. */
    LABEL,
}

/** One line of a shopping cart. Nutrition is per 100 g; totals use packG x count. */
data class CartItem(
    val id: String,
    val name: String,
    val categoryId: String?,
    val kind: GroceryKind,
    val packG: Double,
    val count: Int,
    val per100g: Nutrients,
    val addedSugarPer100g: Double,
    val source: CartSource,
    /** True when the pack size was guessed from the category. */
    val sizeGuessed: Boolean = false,
) {
    val totalG: Double get() = packG * count
    val total: Nutrients get() = per100g * (totalG / 100)
    val addedSugarG: Double get() = addedSugarPer100g * totalG / 100
    val category: GroceryCategory? get() = categoryId?.let { Groceries.byId(it) }

    val fromLabel: Boolean get() = source == CartSource.SCANNED || source == CartSource.LABEL

    /**
     * Applies label values. Carbs and fat are scaled with calories so totals stay consistent;
     * protein and sugar are taken as given.
     */
    fun withLabel(packG: Double, kcalPer100: Double, proteinPer100: Double, sugarPer100: Double?): CartItem {
        val old = per100g
        val rest = old.kcal - 4 * old.proteinG
        val restNew = (kcalPer100 - 4 * proteinPer100).coerceAtLeast(0.0)
        val f = if (rest > 0) restNew / rest else 0.0
        return copy(
            packG = packG,
            per100g = Nutrients(kcalPer100, proteinPer100, old.carbsG * f, old.fatG * f, old.fibreG),
            addedSugarPer100g = sugarPer100 ?: addedSugarPer100g,
            source = CartSource.LABEL,
            sizeGuessed = false,
        )
    }
}

object CartReader {
    private val SIZE = Regex("(\\d+(?:\\.\\d+)?)\\s*(kg|kgs|g|gm|gms|gram|grams|ml|l|ltr|litre|liter|litres)\\b")
    private val MULTI = Regex("(\\d+)\\s*[x×]\\s*(\\d+(?:\\.\\d+)?)\\s*(kg|g|gm|ml|l|ltr)\\b|(\\d+(?:\\.\\d+)?)\\s*(kg|g|gm|ml|l|ltr)\\s*[x×]\\s*(\\d+)\\b")
    private val PIECES = Regex("(\\d+)\\s*(pcs|pc|pieces|piece|nos|n|eggs|units)\\b|pack of (\\d+)")
    private val STEPPER = Regex("^[-–−\\s]*(\\d{1,2})[\\s+]*$")
    private val PRICE = Regex("₹|\\brs\\.?\\s*\\d|^\\s*\\d+\\s*$|mrp", RegexOption.IGNORE_CASE)
    /** Words from the app's own UI (bill, delivery, coupons). Matched as whole words, so "coffee" isn't "fee". */
    private val NOISE_WORDS = setOf("delivery", "deliver", "delivered", "bill", "total", "subtotal", "coupon", "coupons",
        "saved", "save", "savings", "tip", "item", "items", "checkout", "proceed", "pay", "offer", "offers", "apply",
        "cart", "minute", "minutes", "mins", "address", "handling", "fee", "fees", "gst", "instamart", "blinkit", "zepto",
        "bigbasket", "swiggy", "login", "cancel", "cancellation", "policy", "charges", "charge", "donate", "wishlist",
        "wallet", "upi", "schedule", "cashback", "coins", "z", "member", "club", "priority", "support", "locked",
        "earn", "redeemed", "membership", "options")
    /** Payment and checkout words that always mean app text, even next to a product word ("slice UPI"). */
    private val STRONG_NOISE = setOf("upi", "wallet", "payment", "pay", "paytm", "gpay", "phonepe", "coupon", "coupons",
        "cashback", "emi", "card", "simpl", "lazypay", "cod")
    /** Buttons on suggestion rows ("Special deals", "You might also like"): items not in the cart. */
    private val ADD_BUTTONS = setOf("add", "+ add", "add +", "+add", "add+")
    /** Phrases that mark a suggestion or app text even when a food is named ("Knorr Sauce is available for ₹99"). */
    private val STRONG_PHRASES = listOf("available for", "add to cart", "out of stock", "you might also like",
        "frequently bought", "notify me", "sold out")
    /** Accessibility labels of − and + buttons, when the quantity number itself isn't exposed. */
    private val STEPPER_LABELS = Regex("^[−\\-+]$|^(decrease|increase|remove|reduce|minus|plus)\\b.*|.*\\b(quantity|qty)\\b.*",
        RegexOption.IGNORE_CASE)
    private val QTY_IN_LABEL = Regex("(?:quantity|qty)\\D{0,6}(\\d{1,2})", RegexOption.IGNORE_CASE)
    private val NOISE_PHRASES = listOf("add more", "you save", "feeding india", "to pay", "view all", "select delivery")

    /** Pack weight in grams (ml counted as g) and count multiplier, from text like "500 ml", "2 x 200 g", "6 pcs". */
    fun size(text: String, category: GroceryCategory?): Pair<Double, Int>? {
        val t = text.lowercase()
        MULTI.find(t)?.let { m ->
            val g = m.groupValues
            return if (g[1].isNotEmpty()) grams(g[2].toDouble(), g[3]) to g[1].toInt()
            else grams(g[4].toDouble(), g[5]) to g[6].toInt()
        }
        if (category?.pieceG != null) {
            PIECES.find(t)?.let { m ->
                val pcs = (m.groupValues[1].ifEmpty { m.groupValues[3] }).toIntOrNull()
                if (pcs != null && pcs in 1..60) return pcs * category.pieceG to 1
            }
        }
        SIZE.find(t)?.let { m -> return grams(m.groupValues[1].toDouble(), m.groupValues[2]) to 1 }
        return null
    }

    private fun grams(v: Double, unit: String) = when (unit) {
        "kg", "kgs", "l", "ltr", "litre", "liter", "litres" -> v * 1000
        else -> v
    }

    /**
     * App text (bill, delivery, coupons), not a product. A line naming a known food is never noise,
     * even with a word like "gift" or "offer" in it ("Ferrero Rocher Chocolate Gift Pack").
     */
    private fun isNoise(line: String): Boolean {
        val l = line.lowercase()
        if (PRICE.containsMatchIn(l) || l.count { it.isLetter() } < 3) return true
        val words = l.split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        if (words.any { it in STRONG_NOISE } || STRONG_PHRASES.any { l.contains(it) }) return true
        val looksLikeUi = words.any { it in NOISE_WORDS } || NOISE_PHRASES.any { l.contains(it) }
        return looksLikeUi && Groceries.classify(line) == null
    }

    /** Builds an item from a product name (typed, or read from a screenshot). Null if the type isn't known. */
    fun item(id: String, name: String, source: CartSource, count: Int = 1, extraSizeText: String = ""): CartItem? {
        val cat = Groceries.classify(name) ?: return null
        val sized = size("$name $extraSizeText", cat)
        return CartItem(id, name.trim(), cat.id, cat.kind, sized?.first ?: cat.defaultPackG,
            max(1, count * (sized?.second ?: 1)), cat.per100g, cat.addedSugarG, source, sizeGuessed = sized == null)
    }

    /** An item from a scanned barcode, using the product's real label values. */
    fun fromProduct(id: String, p: Product): CartItem {
        val cat = Groceries.classify(p.displayName)
        val n = p.per100g
        val kind = cat?.kind ?: when {
            (p.sugarG ?: 0.0) >= 20 -> GroceryKind.TREAT
            n.fatG >= 25 && n.proteinG < 10 -> GroceryKind.TREAT
            n.kcal > 0 && n.proteinG / n.kcal * 100 >= 8 -> GroceryKind.PROTEIN
            else -> GroceryKind.NEUTRAL
        }
        val sugar = when {
            cat?.kind == GroceryKind.DAIRY || cat?.kind == GroceryKind.PRODUCE -> 0.0
            p.sugarG != null -> p.sugarG
            else -> cat?.addedSugarG ?: 0.0
        }
        return CartItem(id, p.displayName, cat?.id, kind, p.packG ?: cat?.defaultPackG ?: 100.0, 1, n, sugar,
            CartSource.SCANNED, sizeGuessed = p.packG == null)
    }

    private val PRICE_TOKEN = Regex("(₹|rs\\.?)\\s*\\d+(?:[.,]\\d+)?", RegexOption.IGNORE_CASE)

    /**
     * Fallback when each cart row arrives as a single text, e.g. "Amul Taaza Milk 1 pack (500 ml) ₹27".
     * Prices are dropped; a row needs a known grocery and a size to count.
     */
    fun fromRows(rows: List<String>, newId: () -> String): List<CartItem> = rows.mapNotNull { row ->
        val t = fixOcr(PRICE_TOKEN.replace(row, " "))
        if (!SIZE.containsMatchIn(t) || t.count { it.isLetter() } < 6) return@mapNotNull null
        if (isNoise(PRICE_TOKEN.replace(row, " "))) return@mapNotNull null
        item(newId(), row.replace(PRICE_TOKEN, "").trim(), CartSource.SCREENSHOT)
    }

    /** OCR often reads "ml" as "mI" or "m1"; fix that before looking for sizes. */
    private fun fixOcr(t: String) = t.lowercase().replace(Regex("(\\d)\\s*m[i1|]\\b"), "$1 ml")

    private fun isSizeLine(t: String) = !t.contains("₹") && SIZE.containsMatchIn(fixOcr(t))

    /**
     * Reads a cart screenshot (Blinkit, Zepto, Instamart: photo on the left, name, size and price on the right,
     * a − n + stepper beside it).
     * - Text printed on the product photos is ignored: it sits left of the text column, or is tiny.
     * - A product name may wrap onto two or three lines; they're joined before classifying.
     * - Size comes from the next size line ("1 pack (500 ml)"), quantity from the stepper on the same row.
     * Returns the items and product-looking names that weren't recognised.
     */
    fun fromScreenshot(
        lines: List<OcrLine>,
        /** Live reading (bubble): only rows with a quantity control count, so suggestions never do. */
        requireStepper: Boolean = false,
        newId: () -> String,
    ): Pair<List<CartItem>, List<String>> {
        val all = lines.filter { it.text.isNotBlank() }
        if (all.isEmpty()) return emptyList<CartItem>() to emptyList()
        val heights = all.map { it.height }.sorted()
        val medianH = heights[heights.size / 2].coerceAtLeast(1)
        var usable = all.filter { it.height >= 0.6 * medianH }
        // The cart's text column: where most size lines start (rows line up; carousel cards don't).
        // Ties go to the leftmost column.
        val sizeLefts = usable.filter { isSizeLine(it.text) }.map { it.left }
        val textLeft = sizeLefts.groupBy { l -> sizeLefts.count { kotlin.math.abs(it - l) <= 20 } }
            .maxByOrNull { it.key }?.value?.minOrNull()
        if (textLeft != null) usable = usable.filter { it.left >= textLeft - 40 }
        val sorted = usable.sortedWith(compareBy({ it.centerY }, { it.left }))
        val col = textLeft ?: sorted.minOf { it.left }
        fun inColumn(l: OcrLine) = kotlin.math.abs(l.left - col) <= 40
        fun isStepper(l: OcrLine) = STEPPER.matches(l.text.trim())
        fun isStepperControl(l: OcrLine) = isStepper(l) || STEPPER_LABELS.matches(l.text.trim())

        val items = mutableListOf<CartItem>()
        val unknown = mutableListOf<String>()
        val used = HashSet<OcrLine>()
        var i = 0
        while (i < sorted.size) {
            val first = sorted[i]
            if (first in used || !inColumn(first) || isStepper(first) || isSizeLine(first.text) || isNoise(first.text)) {
                i++; continue
            }
            // Join wrapped name lines.
            val nameLines = mutableListOf(first)
            var k = i + 1
            while (k < sorted.size && nameLines.size < 3) {
                val l = sorted[k]
                if (!inColumn(l)) { k++; continue }          // price/stepper on the right: skip over
                if (isSizeLine(l.text) || isNoise(l.text) || isStepper(l)) break
                if (l.top - nameLines.last().bottom > 1.2 * medianH) break
                nameLines += l; k++
            }
            val name = nameLines.joinToString(" ") { it.text.trim() }.replace(Regex("\\s*\\|\\s*"), " ").trim()
            val cat = Groceries.classify(name)

            // Size: first size line in the column below the name, before the next product name.
            var sizeLine: OcrLine? = null
            var j = k
            while (j < sorted.size && j <= k + 6) {
                val l = sorted[j]
                if (inColumn(l) && isSizeLine(l.text)) { sizeLine = l; break }
                if (inColumn(l) && !isNoise(l.text) && !isStepper(l)) break
                j++
            }
            val top = nameLines.first().top
            val bottom = (sizeLine ?: nameLines.last()).bottom
            nameLines.forEach { used += it }
            sizeLine?.let { used += it }

            if (cat == null) {
                if (sizeLine != null && name !in unknown) unknown += name
                i = k; continue
            }
            fun onRow(l: OcrLine) = !inColumn(l) && l.centerY >= top - medianH && l.centerY <= bottom + medianH / 2
            // A suggestion with an ADD button isn't in the cart.
            if (sorted.any { onRow(it) && it.text.trim().lowercase() in ADD_BUTTONS }) { i = k; continue }
            // Quantity: the stepper number on this item's row (it may sit a little above the name).
            val stepped = sorted.filter { onRow(it) && isStepper(it) }
                .minByOrNull { kotlin.math.abs(it.centerY - nameLines.first().centerY) }
                ?.let { STEPPER.find(it.text.trim())?.groupValues?.get(1)?.toIntOrNull() }?.takeIf { it in 1..20 }
            val labelled = sorted.filter { onRow(it) && isStepperControl(it) }
            val fromLabel = labelled.firstNotNullOfOrNull { QTY_IN_LABEL.find(it.text)?.groupValues?.get(1)?.toIntOrNull() }
            val hasControl = stepped != null || labelled.isNotEmpty()
            if (requireStepper && !hasControl) { i = k; continue }
            // A cart row has a quantity control or a pack size; a stray line ("slice UPI") has neither.
            if (!hasControl && sizeLine == null) { i = k; continue }
            val qty = stepped ?: fromLabel?.takeIf { it in 1..20 }
            item(newId(), name, CartSource.SCREENSHOT, qty ?: 1, sizeLine?.text?.let(::fixOcr) ?: "")?.let { items += it }
            i = k
        }
        return items to unknown.take(6)
    }
}

data class Swap(val item: CartItem, val text: String)

data class CartScore(
    val score: Int,
    val grade: String,
    val headline: String,
    val scoredKcal: Int,
    val proteinG: Int,
    val proteinPer100Kcal: Double,
    val targetPer100Kcal: Double,
    val treatShare: Double,
    val addedSugarG: Int,
    val wholeShare: Double,
    /** Days of the user's protein target this cart covers. */
    val proteinDays: Double,
    val swaps: List<Swap>,
    val adds: List<String>,
    val pantry: List<CartItem>,
    /** Points per part, for the breakdown. */
    val parts: List<Pair<String, Int>>,
)

object CartScorer {
    const val MIN_SCORED_KCAL = 300
    const val SUGAR_LIMIT_PER_1000 = 50.0
    const val WHOLE_GOAL = 0.6

    fun treatLimit(goal: Goal) = when (goal) {
        Goal.CUT -> 0.30
        Goal.MAINTAIN -> 0.40
        Goal.BULK -> 0.50
    }

    /** Null when there's too little (besides pantry staples) to score. */
    fun score(items: List<CartItem>, targets: Targets, goal: Goal, diet: DietType): CartScore? {
        val pantry = items.filter { it.kind == GroceryKind.PANTRY }
        val scored = items - pantry.toSet()
        val kcal = scored.sumOf { it.total.kcal }
        if (kcal < MIN_SCORED_KCAL) return null
        val protein = scored.sumOf { it.total.proteinG }
        val ratio = protein / kcal * 100
        val target = targets.proteinG.toDouble() / targets.calorieTarget * 100
        val treatKcal = scored.filter { it.kind == GroceryKind.TREAT }.sumOf { it.total.kcal }
        val treatShare = treatKcal / kcal
        val sugar = scored.sumOf { it.addedSugarG }
        val sugarPer1000 = sugar / kcal * 1000
        val wholeKcal = scored.filter { it.category?.whole ?: (it.kind in setOf(GroceryKind.PROTEIN, GroceryKind.DAIRY, GroceryKind.PRODUCE)) }
            .sumOf { it.total.kcal }
        val wholeShare = wholeKcal / kcal

        val pProtein = (40 * min(1.0, ratio / target)).roundToInt()
        // Full points up to a third of the limit, none at 1.5x the limit, straight line between.
        val limit = treatLimit(goal)
        val pTreat = (35 * ((1.5 * limit - treatShare) / (1.5 * limit - limit / 3)).coerceIn(0.0, 1.0)).roundToInt()
        val pSugar = (15 * (1 - min(1.0, sugarPer1000 / SUGAR_LIMIT_PER_1000))).roundToInt()
        val pWhole = (10 * min(1.0, wholeShare / WHOLE_GOAL)).roundToInt()
        val score = pProtein + pTreat + pSugar + pWhole

        val grade = when {
            score >= 85 -> "Great cart"
            score >= 70 -> "Good cart"
            score >= 50 -> "Okay cart"
            else -> "Needs work"
        }
        val headline = when {
            pProtein < 28 && pTreat < 20 -> "Heavy on snacks and light on protein for your goal."
            pProtein < 28 -> "Light on protein: about ${"%.1f".format(ratio)} g per 100 kcal, you need ${"%.1f".format(target)}."
            pTreat < 20 || treatShare > limit -> "Snacks and sweets are ${(treatShare * 100).roundToInt()}% of the calories."
            pSugar < 8 -> "A lot of added sugar: about ${sugar.roundToInt()} g."
            else -> "Fits your ${goal.label.lowercase()} goal well."
        }

        val swaps = scored.filter { it.kind == GroceryKind.TREAT && it.category?.swap != null }
            .sortedByDescending { it.total.kcal }.take(3).map { s ->
                val sugarText = if (s.addedSugarG >= 15) ", ${s.addedSugarG.roundToInt()} g sugar" else ""
                val count = if (s.count > 1) " × ${s.count}" else ""
                Swap(s, "${s.name}$count: ${s.total.kcal.roundToInt()} kcal, ${s.total.proteinG.roundToInt()} g protein$sugarText. " +
                    "Try ${s.category!!.swap} instead.")
            }

        val have = scored.mapNotNull { it.categoryId }.toSet()
        val adds = if (ratio >= target * 0.9) emptyList() else proteinAdds(diet).filter { it.first !in have }.take(2)
            .map { (id, text) -> text }

        return CartScore(score, grade, headline, kcal.roundToInt(), protein.roundToInt(), ratio, target, treatShare,
            sugar.roundToInt(), wholeShare, protein / targets.proteinG, swaps, adds, pantry,
            listOf("Protein for your goal" to pProtein, "Snack share" to pTreat, "Added sugar" to pSugar,
                "Whole foods" to pWhole))
    }

    private fun proteinAdds(diet: DietType): List<Pair<String, String>> {
        val veg = listOf(
            "soya" to "Soya chunks, 200 g: about 104 g protein",
            "paneer" to "Paneer, 200 g: 36 g protein",
            "greek_yogurt" to "Greek yogurt or hung curd, 400 g: 36 g protein",
            "pulses" to "Dal or chana, 1 kg: about 220 g protein over the week",
        )
        val egg = listOf("eggs" to "Eggs, 12: 78 g protein")
        val meat = listOf("chicken" to "Chicken breast, 500 g: 110 g protein")
        return when (diet) {
            DietType.VEG, DietType.JAIN -> veg
            DietType.EGG -> egg + veg
            DietType.NON_VEG -> meat + egg + veg
        }
    }
}
