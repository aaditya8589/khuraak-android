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
    fun save(meal: SavedMeal) = write(all().filter { it.id != meal.id } + meal)

    @Synchronized
    fun delete(id: String) = write(all().filter { it.id != id })

    private fun write(list: List<SavedMeal>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().put("id", m.id).put("name", m.name)
                .put("items", JSONArray().apply { m.items.forEach { put(itemJson(it)) } }))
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
