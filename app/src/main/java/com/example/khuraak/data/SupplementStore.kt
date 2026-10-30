package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.StackItem
import com.example.khuraak.domain.SupplementType
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** The user's supplement stack and daily ticks, on the phone. */
class SupplementStore(context: Context) {
    private val prefs = context.getSharedPreferences("khuraak_supplements", Context.MODE_PRIVATE)

    fun stack(): List<StackItem> = try {
        val arr = JSONArray(prefs.getString("stack", null) ?: "[]")
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            val type = runCatching { SupplementType.valueOf(o.getString("type")) }.getOrNull() ?: return@mapNotNull null
            StackItem(
                id = o.getString("id"), type = type, name = o.getString("name"), servingG = o.getDouble("serving_g"),
                perServing = if (o.isNull("kcal")) null else Nutrients(o.getDouble("kcal"), o.getDouble("protein_g"),
                    o.getDouble("carbs_g"), o.getDouble("fat_g"), 0.0),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    fun saveStack(items: List<StackItem>) {
        val arr = JSONArray()
        items.forEach { s ->
            val o = JSONObject().put("id", s.id).put("type", s.type.name).put("name", s.name).put("serving_g", s.servingG)
            val n = s.perServing
            if (n == null) o.put("kcal", JSONObject.NULL)
            else o.put("kcal", n.kcal).put("protein_g", n.proteinG).put("carbs_g", n.carbsG).put("fat_g", n.fatG)
            arr.put(o)
        }
        prefs.edit().putString("stack", arr.toString()).putBoolean("set_up", true).apply()
    }

    /** True once the user has opened the stack screen or dismissed the Today prompt. */
    fun setUp(): Boolean = prefs.getBoolean("set_up", false)
    fun dismissPrompt() = prefs.edit().putBoolean("set_up", true).apply()

    /** Daily (non-caloric) supplements ticked on [date]. */
    fun taken(date: LocalDate): Set<String> =
        prefs.getString("t_$date", "")!!.split(",").filter { it.isNotBlank() }.toSet()

    fun setTaken(date: LocalDate, id: String, taken: Boolean) {
        val now = taken(date)
        prefs.edit().putString("t_$date", (if (taken) now + id else now - id).joinToString(",")).apply()
    }
}
