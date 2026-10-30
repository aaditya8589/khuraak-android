package com.example.khuraak.data

import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.Recipe
import org.json.JSONObject
import java.io.IOException

sealed interface AiAnswer {
    data class Recipes(val message: String, val recipes: List<Recipe>) : AiAnswer
    data class Failed(val message: String) : AiAnswer
}

/**
 * Asks the recipe-ai Supabase function when the library has nothing that fits.
 * The function picks ingredients with the AI and computes calories from Khuraak's own table.
 * Blocking: call on a background thread.
 */
class RecipeAi(private val api: SupabaseApi) {
    fun ask(query: String, diet: DietType, goal: Goal, kcalLeft: Int?, proteinLeft: Int?): AiAnswer {
        if (api.session == null) return AiAnswer.Failed("Sign in (Account, top right of Today) to get AI recipe ideas.")
        val body = JSONObject()
            .put("query", query.take(300))
            .put("diet", when (diet) {
                DietType.VEG -> "veg"; DietType.EGG -> "egg"; DietType.NON_VEG -> "nonveg"; DietType.JAIN -> "jain"
            })
            .put("goal", goal.name.lowercase())
        kcalLeft?.let { body.put("kcal_left", it) }
        proteinLeft?.let { body.put("protein_left", it) }
        return try {
            val o = api.invokeFunction("recipe-ai", body)
            val arr = o.optJSONArray("recipes")
            val recipes = if (arr == null) emptyList() else (0 until arr.length()).map { RecipeRepository.parse(arr.getJSONObject(it)) }
            AiAnswer.Recipes(o.optString("message", ""), recipes)
        } catch (e: ApiException) {
            AiAnswer.Failed(when (e.status) {
                401 -> "Sign in again (Account) to get AI recipe ideas."
                429 -> "You've used today's AI recipe ideas. The recipe library still works, and AI is back tomorrow."
                404, 503 -> "AI recipe ideas aren't switched on yet."
                else -> "The AI couldn't answer just now. Try again in a minute."
            })
        } catch (e: IOException) {
            AiAnswer.Failed("You're offline. AI ideas need the internet; the recipe library works offline.")
        }
    }
}
