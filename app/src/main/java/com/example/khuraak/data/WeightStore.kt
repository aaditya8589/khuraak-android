package com.example.khuraak.data

import android.content.Context
import com.example.khuraak.domain.WeighIn
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

/** Weigh-ins on the phone (one per day), plus which days still need uploading. */
class WeightStore(context: Context) {
    private val file = File(context.filesDir, "weights.json")
    private val prefs = context.getSharedPreferences("khuraak_weights", Context.MODE_PRIVATE)

    @Synchronized
    fun all(): List<WeighIn> {
        if (!file.exists()) return emptyList()
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .map { WeighIn(LocalDate.parse(it.getString("date")), it.getDouble("kg")) }
                .sortedBy { it.date }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun put(date: LocalDate, kg: Double, markDirty: Boolean = true) {
        write(all().filter { it.date != date } + WeighIn(date, kg))
        if (markDirty) edit("dirty") { it + date.toString() }
        edit("deleted") { it - date.toString() }
    }

    @Synchronized
    fun remove(date: LocalDate) {
        write(all().filter { it.date != date })
        edit("dirty") { it - date.toString() }
        edit("deleted") { it + date.toString() }
    }

    fun dirtyDates(): Set<LocalDate> = get("dirty").map { LocalDate.parse(it) }.toSet()
    fun deletedDates(): Set<LocalDate> = get("deleted").map { LocalDate.parse(it) }.toSet()
    fun clearDirty(d: LocalDate) = edit("dirty") { it - d.toString() }
    fun clearDeleted(d: LocalDate) = edit("deleted") { it - d.toString() }

    private fun write(list: List<WeighIn>) {
        val arr = JSONArray()
        list.sortedBy { it.date }.forEach { arr.put(JSONObject().put("date", it.date.toString()).put("kg", it.kg)) }
        file.writeText(arr.toString())
    }

    private fun get(key: String): Set<String> =
        prefs.getString(key, "")!!.split(",").filter { it.isNotBlank() }.toSet()

    private fun edit(key: String, change: (Set<String>) -> Set<String>) {
        prefs.edit().putString(key, change(get(key)).joinToString(",")).apply()
    }
}
