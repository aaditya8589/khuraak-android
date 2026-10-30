package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.MealItem
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.SavedMeal
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Saved meals on the phone ("My usual breakfast"). */
class MealStore(context: Context) {
    private val file = File(context.filesDir, "saved_meals.json")
    private val prefs = context.getSharedPreferences("khuraak_meals", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<SavedMeal> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }.map { o ->
                val items = o.getJSONArray("items")
                SavedMeal(o.getString("id"), o.getString("name"),
                    (0 until items.length()).map { itemFrom(items.getJSONObject(it)) })
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(meal: SavedMeal, markDirty: Boolean = true) {
        write(all().filter { it.id != meal.id } + meal)
        if (markDirty) edit("dirty") { it + meal.id }
    }

    @Synchronized
    fun delete(id: String, markDeleted: Boolean = true) {
        write(all().filter { it.id != id })
        edit("dirty") { it - id }
        if (markDeleted) edit("deleted") { it + id }
    }

    // ---------- sync queue ----------

    fun dirtyIds(): Set<String> = get("dirty")
    fun deletedIds(): Set<String> = get("deleted")
    fun clearDirty(id: String) = edit("dirty") { it - id }
    fun clearDeleted(id: String) = edit("deleted") { it - id }

    /** After signing in: upload every saved meal on this phone. */
    fun markAllDirty() = edit("dirty") { it + all().map { m -> m.id } }

    /** Items as JSON, for the server's items column. */
    fun itemsJson(meal: SavedMeal): JSONArray = JSONArray().apply { meal.items.forEach { put(itemJson(it)) } }

    fun itemsFrom(arr: JSONArray): List<MealItem> = (0 until arr.length()).map { itemFrom(arr.getJSONObject(it)) }

    private fun get(key: String): Set<String> =
        prefs.getString(key, "")!!.split(",").filter { it.isNotBlank() }.toSet()

    private fun edit(key: String, change: (Set<String>) -> Set<String>) {
        synchronized(this) { prefs.edit().putString(key, change(get(key)).joinToString(",")).apply() }
    }

    private fun write(list: List<SavedMeal>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("name", m.name).put("items", itemsJson(m)))
        }
        val tmp = File(file.parentFile, "saved_meals.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(file)
    }

    private fun itemJson(i: MealItem) = JSONObject().apply {
        put("dish_id", i.dishId); put("dish_name", i.dishName); put("quantity", i.quantity)
        put("unit", i.unit); put("grams", i.grams); put("oil", i.oil.name)
        put("kcal", i.nutrients.kcal); put("protein_g", i.nutrients.proteinG); put("carbs_g", i.nutrients.carbsG)
        put("fat_g", i.nutrients.fatG); put("fibre_g", i.nutrients.fibreG)
    }

    private fun itemFrom(o: JSONObject) = MealItem(
        o.getString("dish_id"), o.getString("dish_name"), o.getDouble("quantity"), o.getString("unit"),
        o.getDouble("grams"), OilLevel.valueOf(o.getString("oil")),
        Nutrients(o.getDouble("kcal"), o.getDouble("protein_g"), o.getDouble("carbs_g"),
            o.getDouble("fat_g"), o.getDouble("fibre_g")),
    )
}
