package com.example.khuraak

import com.example.khuraak.domain.Activity
import com.example.khuraak.domain.DietType
import com.example.khuraak.domain.Goal
import com.example.khuraak.domain.KatoriSize
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.MealSource
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Sex
import com.example.khuraak.domain.SyncMapping
import com.example.khuraak.domain.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SyncMappingTest {
    private val today = LocalDate.of(2026, 10, 20)
    private val profile = UserProfile(Sex.MALE, 20, 175.0, 70.5, Activity.MODERATE, Goal.CUT,
        DietType.NON_VEG, MealSource.PG, KatoriSize.LARGE)
    private val entry = LogEntry("8a4f1c1e-0000-4000-8000-000000000001", MealSlot.LUNCH, "NI001", "Roti",
        2.0, "piece", 80.0, OilLevel.NORMAL, Nutrients(192.16, 6.32, 38.5, 0.9, 6.8))

    @Test fun profileRowUsesDatabaseCodes() {
        val r = SyncMapping.profileRow(profile, "uid", today)
        assertEquals("male", r["sex"])
        assertEquals(2006, r["birth_year"])
        assertEquals("nonveg", r["diet_type"])
        assertEquals("moderate", r["activity_level"])
        assertEquals("none", r["training"])
        assertEquals("pg", r["meal_source"])
        assertEquals("cut", r["goal"])
    }

    @Test fun profileRoundTrips() {
        val row = SyncMapping.profileRow(profile, "uid", today)
        val back = SyncMapping.profileFrom(row, 70.5, 250, today)
        assertEquals(profile, back)
    }

    @Test fun missingWeightGivesNoProfile() =
        assertEquals(null, SyncMapping.profileFrom(SyncMapping.profileRow(profile, "u", today), null, null, today))

    @Test fun entryRoundTrips() {
        val row = SyncMapping.entryRow(entry, today, "2026-10-20T13:00:00+05:30")
        assertEquals("lunch", row["meal_slot"])
        assertEquals(192.2, row["kcal"])
        val back = SyncMapping.entryFrom(row)!!
        assertEquals(entry.id, back.id)
        assertEquals(MealSlot.LUNCH, back.slot)
        assertEquals(192.2, back.nutrients.kcal, 0.001)
    }

    @Test fun mergeAddsRemoteAndDropsRemoteDeletes() {
        val other = entry.copy(id = "8a4f1c1e-0000-4000-8000-000000000002", dishName = "Dahi")
        val remoteNew = SyncMapping.entryRow(other, today, "x")
        val remoteDeleted = SyncMapping.entryRow(entry, today, "x") + ("deleted_at" to "2026-10-20T14:00:00Z")
        val merged = SyncMapping.merge(listOf(entry), listOf(remoteNew, remoteDeleted))
        assertEquals(listOf("Dahi"), merged.map { it.dishName })
    }

    @Test fun mergeKeepsLocalOnlyEntries() {
        val merged = SyncMapping.merge(listOf(entry), emptyList())
        assertEquals(1, merged.size)
    }

    @Test fun nonceHashIsSha256Hex() {
        val h = SyncMapping.sha256Hex("abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", h)
        assertTrue(h.length == 64)
    }
}
