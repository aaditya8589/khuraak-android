package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.Recipe
import com.example.khuraak.domain.RecipeIngredient
import org.json.JSONArray
import org.json.JSONObject

/** The healthy recipe library shipped with the app (assets/recipes.json, built by the backend). */
class RecipeRepository(private val context: Context) {
    val recipes: List<Recipe> by lazy {
        val text = context.assets.open("recipes.json").bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONArray("recipes")
        (0 until arr.length()).map { parse(arr.getJSONObject(it)) }
    }

    companion object {
        /** Also used for recipes the AI returns, which have the same shape. */
        fun parse(o: JSONObject): Recipe {
            val ing = o.getJSONArray("ingredients")
            val n = o.getJSONObject("nutrition")
            return Recipe(
                id = o.getString("id"),
                name = o.getString("name"),
                serving = o.optString("serving", "1 serving"),
                ingredients = (0 until ing.length()).map { i ->
                    ing.getJSONObject(i).let { RecipeIngredient(it.getString("name"), it.getDouble("grams")) }
                },
                extras = strings(o.optJSONArray("extras")),
                tags = strings(o.optJSONArray("tags")).toSet(),
                tip = o.optString("tip", ""),
                diet = o.optString("diet", "veg"),
                jain = o.optBoolean("jain"),
                nutrition = Nutrients(n.getDouble("kcal"), n.getDouble("protein_g"), n.getDouble("carbs_g"),
                    n.getDouble("fat_g"), n.getDouble("fibre_g")),
                source = o.optString("source", "library"),
            )
        }

        private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
    }
}
