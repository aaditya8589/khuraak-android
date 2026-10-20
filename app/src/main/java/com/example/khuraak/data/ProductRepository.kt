package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.Product
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Finds packaged products by barcode. Order: this phone's cache, the verified
 * Khuraak catalog, the user's own past submissions, then Open Food Facts.
 * Network calls block: run on a background thread.
 */
class ProductRepository(context: Context, private val api: SupabaseApi) {
    private val file = File(context.filesDir, "products.json")
    private val cache: MutableMap<String, Product> = load()

    fun saved(): List<Product> = synchronized(cache) { cache.values.toList() }

    fun cached(barcode: String): Product? = synchronized(cache) { cache[barcode] }

    /** Looks the barcode up everywhere. Returns null when nobody has it yet. */
    fun lookup(barcode: String): Product? {
        cached(barcode)?.let { return it }
        val found = fromKhuraak(barcode) ?: fromOpenFoodFacts(barcode) ?: return null
        save(found)
        if (found.source == "openfoodfacts") submitQuietly(found)   // tells you which products people scan
        return found
    }

    /** Saves a product on this phone and, when signed in, as the user's submission. */
    fun save(p: Product) {
        synchronized(cache) {
            cache[p.barcode] = p
            val arr = JSONArray()
            cache.values.forEach { arr.put(toJson(it)) }
            file.writeText(arr.toString())
        }
    }

    fun submitQuietly(p: Product) {
        if (api.session == null) return
        try {
            api.upsert("product_submissions", JSONArray().put(submissionRow(p)), "barcode,submitted_by")
        } catch (_: IOException) {
            // Saved on the phone anyway; the shared catalog is a bonus.
        }
    }

    // ---------- sources ----------

    private fun fromKhuraak(barcode: String): Product? {
        if (!SupabaseConfig.isConfigured || api.session == null) return null   // catalog needs sign-in
        return try {
            val verified = api.select("products", "select=*&barcode=eq.$barcode&limit=1")
            if (verified.length() > 0) return fromCatalogRow(verified.getJSONObject(0), "khuraak")
            if (api.session == null) return null
            val mine = api.select("product_submissions", "select=*&barcode=eq.$barcode&limit=1")
            if (mine.length() > 0) fromCatalogRow(mine.getJSONObject(0), "label") else null
        } catch (_: IOException) {
            null
        }
    }

    private fun fromOpenFoodFacts(barcode: String): Product? {
        val fields = "product_name,product_name_en,brands,nutriments,serving_quantity,product_quantity"
        val conn = URL("https://world.openfoodfacts.org/api/v2/product/$barcode.json?fields=$fields")
            .openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "Khuraak/1.0 (Android; github.com/aaditya8589)")
            if (conn.responseCode == 404) return null
            if (conn.responseCode >= 400) throw IOException("Open Food Facts error ${conn.responseCode}")
            val o = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            if (o.optInt("status") != 1) return null
            val p = o.getJSONObject("product")
            val n = p.optJSONObject("nutriments") ?: return null
            val kcal = n.optDouble("energy-kcal_100g").takeUnless { it.isNaN() }
                ?: n.optDouble("energy_100g").takeUnless { it.isNaN() }?.let { it / 4.184 }   // kJ
                ?: return null                                   // no calories: ask the user for the label
            val name = p.optString("product_name").ifBlank { p.optString("product_name_en") }.ifBlank { return null }
            Product(
                barcode = barcode,
                name = name.trim(),
                brand = p.optString("brands").split(",").firstOrNull()?.trim()?.ifBlank { null },
                per100g = Nutrients(kcal, n.dbl("proteins_100g"), n.dbl("carbohydrates_100g"),
                    n.dbl("fat_100g"), n.dbl("fiber_100g")),
                sugarG = n.optDouble("sugars_100g").takeUnless { it.isNaN() },
                servingG = p.optDouble("serving_quantity").takeUnless { it.isNaN() || it <= 0 },
                packG = p.optDouble("product_quantity").takeUnless { it.isNaN() || it <= 0 },
                source = "openfoodfacts",
            )
        } finally {
            conn.disconnect()
        }
    }

    // ---------- mapping ----------

    private fun JSONObject.dbl(k: String) = optDouble(k).takeUnless { it.isNaN() } ?: 0.0
    private fun JSONObject.dblOrNull(k: String) = if (isNull(k)) null else optDouble(k).takeUnless { it.isNaN() }

    private fun fromCatalogRow(o: JSONObject, source: String) = Product(
        barcode = o.getString("barcode"),
        name = o.getString("name"),
        brand = if (o.isNull("brand")) null else o.optString("brand"),
        per100g = Nutrients(o.dbl("kcal"), o.dbl("protein_g"), o.dbl("carbs_g"), o.dbl("fat_g"), o.dbl("fibre_g")),
        sugarG = o.dblOrNull("sugar_g"),
        servingG = o.dblOrNull("serving_g"),
        packG = o.dblOrNull("pack_g"),
        source = source,
    )

    private fun submissionRow(p: Product) = JSONObject().apply {
        put("barcode", p.barcode)
        put("source", if (p.source == "openfoodfacts") "openfoodfacts" else "label")
        put("name", p.name); put("brand", p.brand ?: JSONObject.NULL)
        put("serving_g", p.servingG ?: JSONObject.NULL); put("pack_g", p.packG ?: JSONObject.NULL)
        put("kcal", r1(p.per100g.kcal)); put("protein_g", r1(p.per100g.proteinG))
        put("carbs_g", r1(p.per100g.carbsG)); put("fat_g", r1(p.per100g.fatG)); put("fibre_g", r1(p.per100g.fibreG))
        put("sugar_g", p.sugarG?.let { r1(it) } ?: JSONObject.NULL)
    }

    private fun toJson(p: Product) = JSONObject().apply {
        put("barcode", p.barcode); put("name", p.name); put("brand", p.brand ?: JSONObject.NULL)
        put("kcal", p.per100g.kcal); put("protein_g", p.per100g.proteinG); put("carbs_g", p.per100g.carbsG)
        put("fat_g", p.per100g.fatG); put("fibre_g", p.per100g.fibreG)
        put("sugar_g", p.sugarG ?: JSONObject.NULL); put("serving_g", p.servingG ?: JSONObject.NULL)
        put("pack_g", p.packG ?: JSONObject.NULL); put("source", p.source)
    }

    private fun load(): MutableMap<String, Product> {
        if (!file.exists()) return mutableMapOf()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }.associate { o ->
                o.getString("barcode") to fromCatalogRow(o, o.optString("source", "label"))
            }.toMutableMap()
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun r1(d: Double) = Math.round(d * 10) / 10.0
}
