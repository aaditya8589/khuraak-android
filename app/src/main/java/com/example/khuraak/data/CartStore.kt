package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.CartItem
import com.example.khuraak.domain.CartSource
import com.example.khuraak.domain.GroceryKind
import com.example.khuraak.domain.Nutrients
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** The cart being checked, kept on the phone so it survives leaving the screen. */
class CartStore(context: Context) {
    private val file = File(context.filesDir, "cart.json")

    @Synchronized
    fun load(): List<CartItem> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { from(arr.getJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun save(items: List<CartItem>) {
        val arr = JSONArray()
        items.forEach { arr.put(json(it)) }
        file.writeText(arr.toString())
    }

    private fun json(i: CartItem) = JSONObject().apply {
        put("id", i.id); put("name", i.name); put("category", i.categoryId ?: JSONObject.NULL); put("kind", i.kind.name)
        put("pack_g", i.packG); put("count", i.count); put("sugar", i.addedSugarPer100g); put("source", i.source.name)
        put("size_guessed", i.sizeGuessed)
        put("kcal", i.per100g.kcal); put("protein_g", i.per100g.proteinG); put("carbs_g", i.per100g.carbsG)
        put("fat_g", i.per100g.fatG); put("fibre_g", i.per100g.fibreG)
    }

    private fun from(o: JSONObject) = CartItem(
        id = o.getString("id"), name = o.getString("name"),
        categoryId = if (o.isNull("category")) null else o.getString("category"),
        kind = GroceryKind.valueOf(o.getString("kind")), packG = o.getDouble("pack_g"), count = o.getInt("count"),
        per100g = Nutrients(o.getDouble("kcal"), o.getDouble("protein_g"), o.getDouble("carbs_g"),
            o.getDouble("fat_g"), o.getDouble("fibre_g")),
        addedSugarPer100g = o.getDouble("sugar"), source = CartSource.valueOf(o.getString("source")),
        sizeGuessed = o.optBoolean("size_guessed"),
    )
}
