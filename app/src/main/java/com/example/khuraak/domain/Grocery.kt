package com.example.khuraak.domain

/** How an item counts in a cart score. */
enum class GroceryKind {
    /** Snacks, sweets, sugary drinks: fine sometimes, the score watches their share. */
    TREAT,
    PROTEIN, DAIRY, STAPLE, PRODUCE,
    /** Counted for calories and protein but neither good nor bad (nuts, peanut butter, zero-sugar drinks). */
    NEUTRAL,
    /** Oil, atta, rice, sugar, masala: last for weeks, so they're listed but not scored. */
    PANTRY,
}

/**
 * A type of grocery with typical nutrition per 100 g (or 100 ml).
 * Values are typical Indian label / IFCT figures, used when a product isn't scanned.
 */
data class GroceryCategory(
    val id: String,
    val label: String,
    val kind: GroceryKind,
    val per100g: Nutrients,
    /** Added sugar per 100 g (natural milk and fruit sugar not counted). */
    val addedSugarG: Double,
    /** Typical pack size when the cart doesn't show one. */
    val defaultPackG: Double,
    val keywords: List<String>,
    /** Better swap to suggest, for treats. */
    val swap: String? = null,
    /** Counts as whole / minimally processed food. */
    val whole: Boolean = kind == GroceryKind.PROTEIN || kind == GroceryKind.DAIRY || kind == GroceryKind.PRODUCE,
    /** Grams per piece, for items sold by count (eggs). */
    val pieceG: Double? = null,
)

object Groceries {
    private fun n(kcal: Double, p: Double, c: Double, f: Double, fib: Double) = Nutrients(kcal, p, c, f, fib)
    private val T = GroceryKind.TREAT

    val all: List<GroceryCategory> = listOf(
        // ---- treats ----
        GroceryCategory("chips", "Chips", T, n(540.0, 7.0, 52.0, 33.0, 3.0), 1.0, 52.0,
            listOf("chips", "lays", "lay s", "bingo", "pringles", "wafers", "uncle chips", "doritos", "nachos",
                "cornitos", "tortilla chips", "potato chips"), "roasted makhana or roasted chana"),
        GroceryCategory("puffs", "Puffed & extruded snacks", T, n(520.0, 6.0, 60.0, 28.0, 2.0), 3.0, 90.0,
            listOf("kurkure", "puffs", "cheetos", "crax", "ringz", "mad angles", "tedhe medhe"), "roasted makhana or roasted chana"),
        GroceryCategory("namkeen", "Namkeen & bhujia", T, n(550.0, 13.0, 40.0, 38.0, 6.0), 2.0, 200.0,
            listOf("namkeen", "bhujia", "haldiram", "haldirams", "mixture", "sev", "chakli", "mathri", "khatta meetha",
                "navratan", "chana jor garam", "moong dal namkeen", "bikaji", "balaji"), "roasted chana (half the fat, more protein)"),
        GroceryCategory("cream_biscuits", "Cream biscuits & cookies", T, n(490.0, 5.0, 68.0, 22.0, 2.0), 35.0, 120.0,
            listOf("oreo", "bourbon", "cream biscuit", "cream biscuits", "dark fantasy", "hide seek", "hide and seek",
                "good day", "cookies", "cookie", "jim jam", "choco chip", "unibic", "bounce", "milano"), "a handful of peanuts or roasted chana"),
        GroceryCategory("biscuits", "Biscuits & rusk", T, n(450.0, 7.0, 74.0, 14.0, 2.0), 22.0, 250.0,
            listOf("biscuit", "biscuits", "parle g", "parle", "marie", "digestive", "nutri choice", "rusk", "toast",
                "krackjack", "monaco", "milk bikis", "tiger", "50 50"), "roasted chana or makhana"),
        GroceryCategory("chocolate", "Chocolate", T, n(535.0, 7.0, 58.0, 30.0, 2.0), 52.0, 50.0,
            listOf("chocolate", "dairy milk", "cadbury", "kitkat", "kit kat", "5 star", "perk", "munch", "snickers",
                "ferrero", "galaxy", "silk", "nutella", "gems", "eclairs", "milkybar", "bar one"),
            "one small piece of 70% dark chocolate"),
        GroceryCategory("dark_chocolate", "Dark chocolate", T, n(580.0, 8.0, 36.0, 43.0, 11.0), 28.0, 80.0,
            listOf("dark chocolate", "70 dark", "85 dark", "bournville", "amul dark")),
        GroceryCategory("sweets", "Mithai & sweets", T, n(420.0, 6.0, 58.0, 18.0, 1.0), 45.0, 500.0,
            listOf("mithai", "rasgulla", "gulab jamun", "soan papdi", "ladoo", "laddu", "barfi", "kaju katli", "peda",
                "halwa", "sweets", "rasmalai", "jalebi", "chikki"), "fresh fruit or curd with honey"),
        GroceryCategory("cake", "Cakes & pastries", T, n(400.0, 5.0, 55.0, 18.0, 1.0), 30.0, 200.0,
            listOf("cake", "muffin", "brownie", "pastry", "swiss roll", "croissant", "donut", "doughnut", "chocopie",
                "choco pie"), "Greek yogurt with fruit"),
        GroceryCategory("ice_cream", "Ice cream", T, n(210.0, 3.5, 26.0, 10.0, 0.5), 22.0, 500.0,
            listOf("ice cream", "icecream", "kwality walls", "cornetto", "magnum", "kulfi", "frozen dessert", "havmor",
                "baskin", "vadilal"), "curd with fruit, or a high-protein ice cream"),
        GroceryCategory("soft_drink", "Soft drinks", T, n(43.0, 0.0, 10.6, 0.0, 0.0), 10.6, 750.0,
            listOf("coke", "coca cola", "pepsi", "sprite", "thums up", "thumbs up", "fanta", "limca", "mountain dew",
                "7up", "mirinda", "soft drink", "cold drink", "iced tea", "campa", "tonic"),
            "chaas, plain nimbu pani or a zero-sugar drink"),
        GroceryCategory("juice", "Packaged juice & fruit drinks", T, n(55.0, 0.2, 13.5, 0.0, 0.2), 13.0, 1000.0,
            listOf("juice", "real fruit", "tropicana", "frooti", "maaza", "slice", "paper boat", "b natural", "appy",
                "fruit drink", "mango drink", "nectar"), "whole fruit (same taste, with fibre)"),
        GroceryCategory("energy_drink", "Energy & glucose drinks", T, n(45.0, 0.0, 11.0, 0.0, 0.0), 11.0, 250.0,
            listOf("red bull", "monster", "sting", "gatorade", "energy drink", "glucon d", "glucose", "electral"),
            "water, or an electrolyte drink without sugar"),
        GroceryCategory("flavoured_milk", "Flavoured milk & cold coffee", T, n(80.0, 3.0, 12.0, 2.0, 0.0), 10.0, 200.0,
            listOf("flavoured milk", "flavored milk", "chocolate milk", "cold coffee", "kool", "hersheys", "milkshake",
                "starbucks", "frappe", "badam milk"), "toned milk, or a high-protein milkshake"),
        GroceryCategory("lassi", "Sweet lassi", T, n(95.0, 3.0, 15.0, 2.5, 0.0), 12.0, 200.0,
            listOf("lassi", "sweet lassi", "mango lassi"), "chaas or plain curd"),
        GroceryCategory("noodles", "Instant noodles & cup pasta", T, n(450.0, 8.0, 60.0, 18.0, 3.0), 3.0, 70.0,
            listOf("maggi", "maggi masala", "noodles", "yippee", "top ramen", "cup noodles", "ramen", "instant pasta", "knorr", "soupy",
                "wai wai", "ching s", "chings"), "poha, upma or masala oats"),
        GroceryCategory("sugary_cereal", "Sugary breakfast cereal", T, n(390.0, 6.0, 82.0, 3.5, 4.0), 30.0, 375.0,
            listOf("chocos", "loops", "frosties", "coco pops", "choco flakes", "honey crunch", "fills", "kelloggs chocos"),
            "oats or muesli without added sugar"),
        GroceryCategory("sweet_spreads", "Jam, ketchup & sauces", T, n(200.0, 0.5, 48.0, 0.0, 1.0), 40.0, 400.0,
            listOf("jam", "ketchup", "sauce", "kissan", "syrup", "chocolate spread", "maple"),
            "green chutney or unsweetened peanut butter"),
        GroceryCategory("mayo", "Mayonnaise & creamy dips", T, n(600.0, 1.0, 8.0, 62.0, 0.0), 4.0, 250.0,
            listOf("mayonnaise", "mayo", "cheese dip", "sandwich spread", "veeba", "fun foods", "dressing"),
            "hung curd dip"),
        GroceryCategory("frozen_snacks", "Frozen fried snacks", T, n(250.0, 5.0, 30.0, 12.0, 2.0), 2.0, 400.0,
            listOf("french fries", "fries", "nuggets", "smiles", "mccain", "spring roll", "frozen samosa", "aloo tikki",
                "momos", "frozen"), "paneer tikka or roasted veggies"),
        GroceryCategory("pizza", "Pizza, burgers & ready meals", T, n(270.0, 10.0, 30.0, 12.0, 2.0), 3.0, 300.0,
            listOf("pizza", "burger", "ready to eat", "ready meal", "mtr", "haldiram ready", "biryani pack"),
            "dal, roti and sabzi at home"),

        // ---- protein ----
        GroceryCategory("whey", "Whey & protein powder", GroceryKind.PROTEIN, n(390.0, 75.0, 8.0, 5.0, 0.0), 3.0, 1000.0,
            listOf("whey", "protein powder", "muscleblaze", "optimum nutrition", "on gold", "isolate", "plant protein",
                "nakpro", "avvatar", "asitis")),
        GroceryCategory("protein_bar", "Protein bars", GroceryKind.PROTEIN, n(380.0, 25.0, 40.0, 13.0, 8.0), 10.0, 60.0,
            listOf("protein bar", "yoga bar", "yogabar", "ritebite", "rite bite", "max protein", "whole truth", "phab",
                "protein cookie")),
        GroceryCategory("paneer", "Paneer", GroceryKind.PROTEIN, n(265.0, 18.0, 1.5, 20.0, 0.0), 0.0, 200.0,
            listOf("paneer", "cottage cheese", "malai paneer")),
        GroceryCategory("tofu", "Tofu", GroceryKind.PROTEIN, n(85.0, 9.0, 2.0, 4.5, 1.0), 0.0, 200.0, listOf("tofu")),
        GroceryCategory("soya", "Soya chunks", GroceryKind.PROTEIN, n(345.0, 52.0, 33.0, 0.5, 13.0), 0.0, 200.0,
            listOf("soya chunks", "soya", "soy chunks", "nutrela", "soya granules", "soya badi")),
        GroceryCategory("pulses", "Dal & pulses", GroceryKind.PROTEIN, n(340.0, 22.0, 57.0, 1.5, 10.0), 0.0, 1000.0,
            listOf("dal", "daal", "toor", "arhar", "moong", "masoor", "urad", "chana dal", "rajma", "chole",
                "kabuli chana", "kala chana", "lobia", "chickpeas", "lentils", "lentil", "chana")),
        GroceryCategory("roasted_chana", "Roasted chana", GroceryKind.PROTEIN, n(360.0, 22.0, 55.0, 5.0, 17.0), 0.0, 500.0,
            listOf("roasted chana", "bhuna chana", "roasted gram")),
        GroceryCategory("eggs", "Eggs", GroceryKind.PROTEIN, n(145.0, 13.0, 1.0, 10.0, 0.0), 0.0, 300.0,
            listOf("eggs", "egg", "anda", "ande"), pieceG = 50.0),
        GroceryCategory("chicken", "Chicken", GroceryKind.PROTEIN, n(130.0, 22.0, 0.0, 4.5, 0.0), 0.0, 500.0,
            listOf("chicken", "breast", "boneless", "curry cut", "keema", "drumstick")),
        GroceryCategory("fish", "Fish & seafood", GroceryKind.PROTEIN, n(110.0, 20.0, 0.0, 3.0, 0.0), 0.0, 500.0,
            listOf("fish", "rohu", "salmon", "prawns", "prawn", "basa", "tuna", "surmai", "pomfret", "seer")),
        GroceryCategory("mutton", "Mutton", GroceryKind.PROTEIN, n(200.0, 19.0, 0.0, 13.0, 0.0), 0.0, 500.0,
            listOf("mutton", "goat", "lamb")),
        GroceryCategory("greek_yogurt", "Greek & high-protein yogurt", GroceryKind.PROTEIN, n(80.0, 9.0, 6.0, 2.5, 0.0), 4.0, 400.0,
            listOf("greek yogurt", "greek", "hung curd", "skyr", "high protein curd", "protein yogurt", "epigamia",
                "high protein dahi")),

        // ---- dairy ----
        GroceryCategory("curd", "Curd", GroceryKind.DAIRY, n(62.0, 3.5, 4.5, 3.3, 0.0), 0.0, 400.0,
            listOf("curd", "dahi", "yogurt", "yoghurt", "masti dahi")),
        GroceryCategory("milk", "Toned milk", GroceryKind.DAIRY, n(58.0, 3.2, 4.8, 3.0, 0.0), 0.0, 500.0,
            listOf("milk", "toned milk", "taaza", "double toned", "skimmed", "skim", "mother dairy", "nandini")),
        GroceryCategory("milk_full", "Full cream milk", GroceryKind.DAIRY, n(88.0, 3.3, 5.0, 6.0, 0.0), 0.0, 500.0,
            listOf("full cream", "amul gold", "full cream milk", "buffalo milk")),
        GroceryCategory("chaas", "Chaas", GroceryKind.DAIRY, n(18.0, 1.0, 2.0, 0.5, 0.0), 0.0, 200.0,
            listOf("chaas", "buttermilk", "chhach", "masala chaas")),
        GroceryCategory("cheese", "Cheese", GroceryKind.DAIRY, n(290.0, 20.0, 2.0, 22.5, 0.0), 0.0, 200.0,
            listOf("cheese", "cheese slices", "cheese slice", "mozzarella", "cheddar"), whole = false),

        // ---- staples ----
        GroceryCategory("oats", "Oats", GroceryKind.STAPLE, n(380.0, 13.0, 62.0, 7.0, 10.0), 1.0, 1000.0,
            listOf("oats", "oatmeal", "rolled oats", "quaker", "saffola oats", "masala oats"), whole = true),
        GroceryCategory("muesli", "Muesli & granola", GroceryKind.STAPLE, n(400.0, 10.0, 65.0, 10.0, 8.0), 15.0, 500.0,
            listOf("muesli", "granola")),
        GroceryCategory("cornflakes", "Corn flakes", GroceryKind.STAPLE, n(380.0, 7.0, 84.0, 0.5, 3.0), 8.0, 475.0,
            listOf("corn flakes", "cornflakes")),
        GroceryCategory("bread", "White bread & pav", GroceryKind.STAPLE, n(250.0, 8.0, 48.0, 2.0, 2.0), 4.0, 400.0,
            listOf("bread", "white bread", "sandwich bread", "pav", "bun", "buns", "burger bun", "pizza base", "kulcha")),
        GroceryCategory("brown_bread", "Brown & multigrain bread", GroceryKind.STAPLE, n(245.0, 9.0, 42.0, 3.0, 6.0), 4.0, 400.0,
            listOf("brown bread", "whole wheat bread", "multigrain", "atta bread", "wheat bread"), whole = true),

        // ---- produce ----
        GroceryCategory("fruit", "Fruit", GroceryKind.PRODUCE, n(60.0, 0.8, 14.0, 0.3, 2.0), 0.0, 1000.0,
            listOf("apple", "apples", "banana", "bananas", "kela", "orange", "oranges", "mango", "grapes", "papaya",
                "watermelon", "pomegranate", "anar", "guava", "kiwi", "pear", "fruit", "fruits", "berries",
                "strawberry", "pineapple", "chikoo", "muskmelon")),
        GroceryCategory("veg", "Vegetables", GroceryKind.PRODUCE, n(32.0, 1.8, 5.0, 0.3, 2.5), 0.0, 500.0,
            listOf("onion", "onions", "tomato", "tomatoes", "potato", "potatoes", "aloo", "spinach", "palak",
                "cauliflower", "gobhi", "cabbage", "carrot", "carrots", "capsicum", "cucumber", "beans", "peas", "matar",
                "bhindi", "okra", "lauki", "brinjal", "baingan", "broccoli", "mushroom", "mushrooms", "coriander",
                "dhania", "methi", "ginger", "garlic", "lemon", "vegetables", "vegetable", "veggies", "salad", "sprouts",
                "sweet corn", "beetroot", "pumpkin", "chilli", "chillies", "mint")),

        // ---- neutral ----
        GroceryCategory("nuts", "Nuts & seeds", GroceryKind.NEUTRAL, n(600.0, 20.0, 15.0, 52.0, 9.0), 0.0, 200.0,
            listOf("almonds", "almond", "badam", "cashew", "cashews", "kaju", "walnut", "walnuts", "akhrot", "pistachio",
                "pista", "peanuts", "peanut", "mungfali", "seeds", "chia", "flax", "pumpkin seeds", "dry fruits", "trail mix"),
            whole = true),
        GroceryCategory("peanut_butter", "Peanut butter", GroceryKind.NEUTRAL, n(590.0, 25.0, 20.0, 48.0, 6.0), 6.0, 350.0,
            listOf("peanut butter", "pintola", "myfitness", "alpino")),
        GroceryCategory("makhana", "Makhana", GroceryKind.NEUTRAL, n(350.0, 10.0, 77.0, 0.1, 0.0), 0.0, 100.0,
            listOf("makhana", "fox nut", "fox nuts", "lotus seed"), whole = true),
        GroceryCategory("zero_drink", "Zero-sugar drinks & water", GroceryKind.NEUTRAL, n(0.0, 0.0, 0.0, 0.0, 0.0), 0.0, 300.0,
            listOf("diet coke", "coke zero", "pepsi black", "zero sugar", "sugar free", "water", "sparkling water",
                "soda water", "bisleri", "kinley", "aquafina")),
        GroceryCategory("coconut_water", "Coconut water", GroceryKind.NEUTRAL, n(19.0, 0.7, 3.7, 0.2, 1.1), 0.0, 200.0,
            listOf("coconut water", "tender coconut", "nariyal pani")),

        // ---- pantry (not scored) ----
        GroceryCategory("fats", "Oil, ghee & butter", GroceryKind.PANTRY, n(880.0, 0.0, 0.0, 99.0, 0.0), 0.0, 1000.0,
            listOf("oil", "ghee", "butter", "refined", "mustard oil", "olive oil", "sunflower", "rice bran", "fortune",
                "saffola", "amul butter")),
        GroceryCategory("grains", "Atta, rice & flours", GroceryKind.PANTRY, n(350.0, 9.0, 72.0, 1.5, 6.0), 0.0, 5000.0,
            listOf("atta", "rice", "basmati", "maida", "suji", "rava", "sooji", "besan", "poha", "dalia", "flour",
                "millet", "ragi", "jowar", "bajra", "quinoa", "aashirvaad", "india gate")),
        GroceryCategory("sugar", "Sugar, jaggery & honey", GroceryKind.PANTRY, n(390.0, 0.0, 99.0, 0.0, 0.0), 0.0, 1000.0,
            listOf("sugar", "jaggery", "gud", "honey", "shakkar", "brown sugar")),
        GroceryCategory("spices", "Spices, tea & coffee", GroceryKind.PANTRY, n(300.0, 10.0, 50.0, 8.0, 20.0), 0.0, 100.0,
            listOf("salt", "masala", "spices", "haldi", "turmeric", "jeera", "chilli powder", "garam masala", "tea",
                "chai patti", "coffee", "nescafe", "bru", "tata tea", "red label", "taj mahal", "hing", "pickle", "achar")),
    )

    private val index: List<Pair<String, GroceryCategory>> =
        all.flatMap { c -> c.keywords.map { k -> normalize(k) to c } }.sortedByDescending { it.first.length }

    fun normalize(s: String): String =
        " " + s.lowercase().replace("&", " and ").replace(Regex("[^a-z0-9%]+"), " ").trim() + " "

    private val ZERO_MARKERS = listOf(" zero ", " diet ", " sugar free ", " no sugar ", " no added sugar ", " sugarfree ")
    private val SWEET_DRINKS = setOf("soft_drink", "energy_drink", "juice", "flavoured_milk")

    /** Best category for a product name: the longest keyword it contains. "Zero"/"diet" drinks are never sugary. */
    fun classify(name: String): GroceryCategory? {
        val n = normalize(name)
        val c = index.firstOrNull { (k, _) -> n.contains(k) }?.second ?: return null
        if (c.id in SWEET_DRINKS && ZERO_MARKERS.any { n.contains(it) }) {
            return if (c.id == "flavoured_milk") c else byId("zero_drink")
        }
        return c
    }

    fun byId(id: String): GroceryCategory? = all.firstOrNull { it.id == id }
}
