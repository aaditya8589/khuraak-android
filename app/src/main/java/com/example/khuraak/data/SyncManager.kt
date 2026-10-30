package com.example.khuraak.data

import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.SyncMapping
import com.example.khuraak.domain.UserProfile
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Local-first sync. The phone is always the source of truth for what you just
 * did; days with changes are queued and uploaded when online. Blocking calls:
 * run on a background thread.
 */
class SyncManager(private val api: SupabaseApi, private val logs: LogStore) {

    val signedIn: Boolean get() = api.session != null

    fun pushProfile(p: UserProfile) {
        val s = api.session ?: return
        val today = LocalDate.now()
        api.upsert("users", arrayOf(SyncMapping.profileRow(p, s.userId, today)), "id")
        api.upsert("weights", arrayOf(SyncMapping.weightRow(p, today)), "user_id,date")
        p.katori?.let { api.upsert("user_utensils", arrayOf(SyncMapping.katoriRow(it)), "user_id,unit") }
    }

    /** Upload new or changed weigh-ins (with trend) and remove deleted ones. */
    fun pushWeights(weights: WeightStore) {
        if (api.session == null) return
        val all = weights.all()
        val trend = com.example.khuraak.domain.Adaptive.trend(all).associateBy { it.date }
        val dirty = weights.dirtyDates()
        val rows = all.filter { it.date in dirty }.map { w ->
            mapOf("date" to w.date.toString(), "weight_kg" to w.kg, "trend_kg" to trend[w.date]?.trendKg?.let { Math.round(it * 100) / 100.0 })
        }
        if (rows.isNotEmpty()) api.upsert("weights", arrayOf(*rows.toTypedArray()), "user_id,date")
        dirty.forEach { weights.clearDirty(it) }
        weights.deletedDates().forEach { d ->
            api.delete("weights", "date=eq.$d")
            weights.clearDeleted(d)
        }
    }

    /** Download weigh-ins from other devices (last 6 months). */
    fun pullWeights(weights: WeightStore) {
        if (api.session == null) return
        val from = LocalDate.now().minusDays(180)
        val rows = api.select("weights", "select=date,weight_kg&date=gte.$from&order=date.asc")
        val local = weights.all().map { it.date }.toSet()
        val deleted = weights.deletedDates()
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            val d = LocalDate.parse(o.getString("date"))
            if (d !in local && d !in deleted) weights.put(d, o.getDouble("weight_kg"), markDirty = false)
        }
    }

    /** Upload new or renamed saved meals, and mark deleted ones (soft delete, so other phones remove them). */
    fun pushMeals(meals: MealStore) {
        if (api.session == null) return
        val now = OffsetDateTime.now().toString()
        val dirty = meals.dirtyIds()
        val rows = meals.all().filter { it.id in dirty }.map { m ->
            mapOf("id" to m.id, "name" to m.name.take(60), "items" to meals.itemsJson(m), "updated_at" to now, "deleted_at" to null)
        }
        if (rows.isNotEmpty()) api.upsert("saved_meals", arrayOf(*rows.toTypedArray()), "id")
        dirty.forEach { meals.clearDirty(it) }
        val gone = meals.deletedIds()
        if (gone.isNotEmpty()) {
            // Only "deleted_at" changes; the name/items columns need values for a new row, so send placeholders
            // that are only used if the meal never reached the server.
            api.upsert("saved_meals", arrayOf(*gone.map {
                mapOf("id" to it, "name" to "deleted", "items" to JSONArray(), "updated_at" to now, "deleted_at" to now)
            }.toTypedArray()), "id")
            gone.forEach { meals.clearDeleted(it) }
        }
    }

    /** Download saved meals from other devices. Local changes not uploaded yet win. */
    fun pullMeals(meals: MealStore) {
        if (api.session == null) return
        val rows = api.select("saved_meals", "select=id,name,items,deleted_at")
        val dirty = meals.dirtyIds()
        val deletedHere = meals.deletedIds()
        val local = meals.all().associateBy { it.id }
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            val id = o.getString("id")
            if (id in dirty || id in deletedHere) continue
            if (!o.isNull("deleted_at")) {
                if (id in local) meals.delete(id, markDeleted = false)
                continue
            }
            val items = o.optJSONArray("items") ?: continue
            meals.save(com.example.khuraak.domain.SavedMeal(id, o.getString("name"), meals.itemsFrom(items)), markDirty = false)
        }
    }

    /** Upload days whose water changed. */
    fun pushWater(water: WaterStore) {
        if (api.session == null) return
        val now = OffsetDateTime.now().toString()
        val dirty = water.dirtyDates()
        if (dirty.isEmpty()) return
        api.upsert("water_logs", arrayOf(*dirty.map {
            mapOf("date" to it.toString(), "ml" to water.get(it), "updated_at" to now)
        }.toTypedArray()), "user_id,date")
        dirty.forEach { water.clearDirty(it) }
    }

    /** Download the last 2 weeks of water from other devices (days changed on this phone win). */
    fun pullWater(water: WaterStore) {
        if (api.session == null) return
        val from = LocalDate.now().minusDays(14)
        val rows = api.select("water_logs", "select=date,ml&date=gte.$from")
        val dirty = water.dirtyDates()
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            val d = LocalDate.parse(o.getString("date"))
            if (d !in dirty) water.set(d, o.getInt("ml"), markDirty = false)
        }
    }

    /** Save the learned maintenance as this week's targets (source = adaptive), or clear it. */
    fun pushMaintenance(kcal: Int?, calorieTarget: Int, proteinG: Int) {
        if (api.session == null) return
        val monday = LocalDate.now().with(java.time.DayOfWeek.MONDAY)
        if (kcal == null) {
            api.delete("targets", "source=eq.adaptive")
        } else {
            api.upsert("targets", arrayOf(mapOf("week_start" to monday.toString(), "tdee_kcal" to kcal,
                "calorie_target" to calorieTarget, "protein_g" to proteinG, "source" to "adaptive")), "user_id,week_start")
        }
    }

    /** Latest learned maintenance saved on the server, if any. */
    fun pullMaintenance(): Int? {
        if (api.session == null) return null
        return api.select("targets", "select=tdee_kcal&source=eq.adaptive&order=week_start.desc&limit=1")
            .firstRow()?.get("tdee_kcal")?.let { (it as Number).toInt() }
    }

    /** Profile saved on the server, or null for a brand-new account. */
    fun pullProfile(): UserProfile? {
        if (api.session == null) return null
        val user = api.select("users", "select=*&limit=1").firstRow() ?: return null
        val weight = api.select("weights", "select=weight_kg&order=date.desc&limit=1").firstRow()
            ?.get("weight_kg")?.let { (it as Number).toDouble() }
        val katori = api.select("user_utensils", "select=volume_ml&unit=eq.katori&limit=1").firstRow()
            ?.get("volume_ml")?.let { (it as Number).toInt() }
        return SyncMapping.profileFrom(user, weight, katori, LocalDate.now())
    }

    /** Upload every queued day. Returns true when nothing is left to send. */
    fun pushPending(): Boolean {
        if (api.session == null) return false
        for (date in logs.dirtyDays()) {
            val entries = logs.load(date)
            if (entries.isNotEmpty()) {
                api.upsert("meal_logs", arrayOf(*entries.map { row(it, date) }.toTypedArray()), "client_id")
            }
            val deleted = logs.deletedEntries(date)
            if (deleted.isNotEmpty()) {
                // Re-send the removed entries with deleted_at set (a soft delete other devices will see).
                val now = OffsetDateTime.now().toString()
                api.upsert("meal_logs",
                    arrayOf(*deleted.map { row(it, date) + ("deleted_at" to now) }.toTypedArray()), "client_id")
                logs.clearDeleted(date)
            }
            logs.clearDirty(date)
        }
        return logs.dirtyDays().isEmpty()
    }

    /** Download a day and merge it into the phone's log (entries added on another device appear). */
    fun pullDay(date: LocalDate): List<LogEntry> {
        val rows = api.select("meal_logs", "select=*&log_date=eq.$date")
        val removedHere = logs.deletedEntries(date).map { it.id }.toSet()   // not uploaded yet
        val remote = (0 until rows.length()).map { rows.getJSONObject(it).toMap() }
            .filter { it["client_id"] !in removedHere }
        val merged = SyncMapping.merge(logs.load(date), remote)
        logs.save(date, merged)
        return merged
    }

    /** After signing in: queue everything on this phone for upload. */
    fun queueAllLocalDays() = logs.allDays().forEach { logs.markDirty(it) }

    fun trySync(work: () -> Unit): String? = try {
        work(); null
    } catch (e: ApiException) {
        e.message
    } catch (e: IOException) {
        "Offline. Changes will upload when you're back online."
    }

    private fun row(e: LogEntry, date: LocalDate): Map<String, Any?> =
        SyncMapping.entryRow(e, date, date.atTime(12, 0).atOffset(OffsetDateTime.now().offset).toString())

    private fun arrayOf(vararg rows: Map<String, Any?>): JSONArray =
        JSONArray().apply { rows.forEach { put(it.toJson()) } }

    private fun Map<String, Any?>.toJson(): JSONObject =
        JSONObject().also { o -> forEach { (k, v) -> o.put(k, v ?: JSONObject.NULL) } }

    private fun JSONArray.firstRow(): Map<String, Any?>? = if (length() == 0) null else getJSONObject(0).toMap()

    private fun JSONObject.toMap(): Map<String, Any?> =
        keys().asSequence().associateWith { k -> if (isNull(k)) null else get(k) }
}
