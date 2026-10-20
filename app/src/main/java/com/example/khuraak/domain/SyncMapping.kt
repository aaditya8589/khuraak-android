package com.example.khuraak.domain

import java.security.MessageDigest
import java.time.LocalDate

/**
 * Converts app data to and from Supabase rows (column name -> value), matching
 * backend/db/schema.sql and 002_auth_sync.sql. Kept free of Android classes so
 * it can be unit tested.
 */
object SyncMapping {

    // ---------- profile ----------

    fun profileRow(p: UserProfile, userId: String, today: LocalDate): Map<String, Any?> = mapOf(
        "id" to userId,
        "sex" to p.sex.name.lowercase(),
        "birth_year" to today.year - p.age,
        "height_cm" to round1(p.heightCm),
        "diet_type" to dietCode(p.diet),
        "goal" to p.goal.name.lowercase(),
        "activity_level" to p.activity.name.lowercase(),
        "training" to p.training.name.lowercase(),
        "meal_source" to mealSourceCode(p.mealSource),
    )

    fun weightRow(p: UserProfile, today: LocalDate): Map<String, Any?> =
        mapOf("date" to today.toString(), "weight_kg" to round1(p.weightKg))

    fun katoriRow(k: KatoriSize): Map<String, Any?> = mapOf("unit" to "katori", "volume_ml" to k.volumeMl)

    /** Rebuilds a profile from the database, e.g. after reinstalling on a new phone. */
    fun profileFrom(
        row: Map<String, Any?>, weightKg: Double?, katoriMl: Int?, today: LocalDate,
    ): UserProfile? = if (weightKg == null) null else try {
        UserProfile(
            sex = Sex.valueOf((row["sex"] as String).uppercase()),
            age = today.year - (row["birth_year"] as Number).toInt(),
            heightCm = (row["height_cm"] as Number).toDouble(),
            weightKg = weightKg,
            activity = Activity.parse(row["activity_level"] as String),
            goal = Goal.valueOf((row["goal"] as String).uppercase()),
            diet = DietType.entries.first { dietCode(it) == row["diet_type"] },
            mealSource = MealSource.entries.first { mealSourceCode(it) == row["meal_source"] },
            katori = katoriMl?.let { ml -> KatoriSize.entries.minByOrNull { kotlin.math.abs(it.volumeMl - ml) } },
            training = Training.parse(row["training"] as? String),
        ).takeIf { it.age >= TargetCalculator.MIN_AGE }
    } catch (e: RuntimeException) {
        null
    }

    fun dietCode(d: DietType) = when (d) {
        DietType.VEG -> "veg"; DietType.EGG -> "egg"; DietType.NON_VEG -> "nonveg"; DietType.JAIN -> "jain"
    }

    fun mealSourceCode(m: MealSource) = when (m) {
        MealSource.HOME -> "home"; MealSource.MESS -> "mess"; MealSource.PG -> "pg"; MealSource.OUTSIDE -> "outside"
    }

    // ---------- food log ----------

    fun entryRow(e: LogEntry, date: LocalDate, eatenAtIso: String): Map<String, Any?> = mapOf(
        "client_id" to e.id,
        "log_date" to date.toString(),
        "eaten_at" to eatenAtIso,
        "meal_slot" to e.slot.name.lowercase(),
        "item_type" to "dish",
        "item_id" to e.dishId,
        "dish_name" to e.dishName,
        "quantity" to round2(e.quantity),
        "unit" to e.unit,
        "grams" to round1(e.grams),
        "oil_level" to e.oil.key,
        "kcal" to round1(e.nutrients.kcal),
        "protein_g" to round1(e.nutrients.proteinG),
        "carbs_g" to round1(e.nutrients.carbsG),
        "fat_g" to round1(e.nutrients.fatG),
        "fibre_g" to round1(e.nutrients.fibreG),
        "log_method" to if (e.unit == "g") "search" else "tap",
        "deleted_at" to null,
    )

    fun entryFrom(row: Map<String, Any?>): LogEntry? = try {
        LogEntry(
            id = row["client_id"] as String,
            slot = MealSlot.valueOf((row["meal_slot"] as String).uppercase()),
            dishId = row["item_id"] as String,
            dishName = row["dish_name"] as? String ?: (row["item_id"] as String),
            quantity = num(row["quantity"]),
            unit = row["unit"] as String,
            grams = num(row["grams"]),
            oil = OilLevel.entries.firstOrNull { it.key == row["oil_level"] } ?: OilLevel.NORMAL,
            nutrients = Nutrients(num(row["kcal"]), num(row["protein_g"]), num(row["carbs_g"]),
                num(row["fat_g"]), num(row["fibre_g"])),
        )
    } catch (e: RuntimeException) {
        null
    }

    /**
     * Merge the server's rows for a day into the local list: new remote entries
     * are added, entries deleted elsewhere are removed, local ones are kept.
     */
    fun merge(local: List<LogEntry>, remoteRows: List<Map<String, Any?>>): List<LogEntry> {
        val deletedRemotely = remoteRows.filter { it["deleted_at"] != null }.mapNotNull { it["client_id"] as? String }.toSet()
        val localIds = local.map { it.id }.toSet()
        val added = remoteRows.filter { it["deleted_at"] == null && it["client_id"] !in localIds }.mapNotNull { entryFrom(it) }
        return local.filter { it.id !in deletedRemotely } + added
    }

    // ---------- Google sign-in nonce ----------

    /** SHA-256 hex of the raw nonce: Google gets the hash, Supabase gets the raw value. */
    fun sha256Hex(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun num(v: Any?): Double = (v as? Number)?.toDouble() ?: (v as? String)?.toDoubleOrNull() ?: 0.0
    private fun round1(d: Double) = Math.round(d * 10) / 10.0
    private fun round2(d: Double) = Math.round(d * 100) / 100.0
}
