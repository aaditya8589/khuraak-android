package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/**
 * Food log saved on the phone, one small JSON file per day. Moves to the
 * backend once sign-in is added.
 */
class LogStore(context: Context) {
    private val dir = File(context.filesDir, "log").apply { mkdirs() }
    private val prefs = context.getSharedPreferences("khuraak_log", Context.MODE_PRIVATE)

    private fun file(date: LocalDate) = File(dir, "$date.json")

    fun load(date: LocalDate): List<LogEntry> {
        val f = file(date)
        if (!f.exists()) return emptyList()
        return try {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()   // a corrupt file shouldn't crash the app
        }
    }

    fun save(date: LocalDate, entries: List<LogEntry>) {
        val arr = JSONArray()
        entries.forEach { arr.put(toJson(it)) }
        val tmp = File(dir, "$date.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file(date))
    }

    /** Calories and protein eaten on each of the last [days] days that have a log. */
    fun dailyIntakes(today: LocalDate, days: Long): List<com.example.khuraak.domain.DayIntake> =
        (0..days).map { today.minusDays(it) }.mapNotNull { d ->
            val e = load(d)
            if (e.isEmpty()) null
            else com.example.khuraak.domain.DayIntake(d, e.sumOf { it.nutrients.kcal }, e.sumOf { it.nutrients.proteinG })
        }

    /** Weekly reports already opened, by week start (so the Monday card shows once). */
    fun reportSeen(weekStart: LocalDate): Boolean = weekStart.toString() in getSet("reports_seen")

    fun markReportSeen(weekStart: LocalDate) = editSet("reports_seen") { it + weekStart.toString() }

    /** Every day that has a log file, for the first upload after signing in. */
    fun allDays(): List<LocalDate> =
        dir.listFiles().orEmpty().mapNotNull { f ->
            f.name.removeSuffix(".json").takeIf { f.name.endsWith(".json") }
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        }

    // ---------- sync queue: days with changes not yet uploaded ----------

    fun markDirty(date: LocalDate) = editSet("dirty") { it + date.toString() }

    fun dirtyDays(): List<LocalDate> = getSet("dirty").mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun clearDirty(date: LocalDate) = editSet("dirty") { it - date.toString() }

    /** Removed entries waiting to be marked deleted on the server. */
    fun markDeleted(date: LocalDate, entry: LogEntry) {
        val f = File(dir, "$date.deleted.json")
        val arr = if (f.exists()) runCatching { JSONArray(f.readText()) }.getOrDefault(JSONArray()) else JSONArray()
        arr.put(toJson(entry))
        f.writeText(arr.toString())
        markDirty(date)
    }

    fun deletedEntries(date: LocalDate): List<LogEntry> {
        val f = File(dir, "$date.deleted.json")
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(f.readText())
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    fun clearDeleted(date: LocalDate) {
        File(dir, "$date.deleted.json").delete()
    }

    private fun getSet(key: String): Set<String> =
        prefs.getString(key, "")!!.split(",").filter { it.isNotBlank() }.toSet()

    private fun editSet(key: String, change: (Set<String>) -> Set<String>) {
        synchronized(this) {
            prefs.edit().putString(key, change(getSet(key)).joinToString(",")).apply()
        }
    }

    /** Most recent dish ids first, for the "Recent" list. */
    fun recentDishIds(): List<String> =
        prefs.getString("recent", "")!!.split(",").filter { it.isNotBlank() }

    fun markRecent(dishId: String) {
        val list = (listOf(dishId) + recentDishIds().filter { it != dishId }).take(10)
        prefs.edit().putString("recent", list.joinToString(",")).apply()
    }

    private fun toJson(e: LogEntry) = JSONObject().apply {
        put("id", e.id); put("slot", e.slot.name); put("dish_id", e.dishId); put("dish_name", e.dishName)
        put("quantity", e.quantity); put("unit", e.unit); put("grams", e.grams); put("oil", e.oil.name)
        put("kcal", e.nutrients.kcal); put("protein_g", e.nutrients.proteinG)
        put("carbs_g", e.nutrients.carbsG); put("fat_g", e.nutrients.fatG); put("fibre_g", e.nutrients.fibreG)
    }

    private fun fromJson(o: JSONObject) = LogEntry(
        id = o.getString("id"),
        slot = MealSlot.valueOf(o.getString("slot")),
        dishId = o.getString("dish_id"),
        dishName = o.getString("dish_name"),
        quantity = o.getDouble("quantity"),
        unit = o.getString("unit"),
        grams = o.getDouble("grams"),
        oil = OilLevel.valueOf(o.getString("oil")),
        nutrients = Nutrients(
            o.getDouble("kcal"), o.getDouble("protein_g"), o.getDouble("carbs_g"),
            o.getDouble("fat_g"), o.getDouble("fibre_g"),
        ),
    )
}
