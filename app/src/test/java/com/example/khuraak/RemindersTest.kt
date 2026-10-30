package com.example.khuraak

import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.ReminderKind
import com.example.khuraak.domain.ReminderSettings
import com.example.khuraak.domain.Reminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class RemindersTest {
    private val on = ReminderSettings(enabled = true)
    private fun at(h: Int, m: Int = 0) = LocalDateTime.of(2026, 10, 22, h, m)

    @Test fun nextIsTheEarliestUpcoming() {
        assertEquals(ReminderKind.WEIGH_IN to at(8), Reminders.next(on, at(3, 30)))
        assertEquals(ReminderKind.LUNCH to at(14, 30), Reminders.next(on, at(11)))
        assertEquals(ReminderKind.DINNER to at(21, 30), Reminders.next(on, at(14, 30)))   // strictly after
    }

    @Test fun afterDinnerGoesToTomorrowMorning() =
        assertEquals(ReminderKind.WEIGH_IN to at(8).plusDays(1), Reminders.next(on, at(22)))

    @Test fun offRemindersAreSkipped() {
        val s = on.copy(times = on.times + (ReminderKind.LUNCH to null) + (ReminderKind.WEIGH_IN to null))
        assertEquals(ReminderKind.DINNER to at(21, 30), Reminders.next(s, at(11)))
        assertNull(Reminders.next(ReminderSettings(enabled = false), at(11)))
        assertNull(Reminders.next(on.copy(times = ReminderKind.entries.associateWith { null }), at(11)))
    }

    @Test fun customTime() {
        val s = on.copy(times = on.times + (ReminderKind.LUNCH to LocalTime.of(13, 15)))
        assertEquals(ReminderKind.LUNCH to at(13, 15), Reminders.next(s, at(11)))
    }

    @Test fun onlyRemindWhenNeeded() {
        assertTrue(Reminders.shouldNotify(ReminderKind.LUNCH, setOf(MealSlot.BREAKFAST), weighedToday = true))
        assertFalse(Reminders.shouldNotify(ReminderKind.LUNCH, setOf(MealSlot.LUNCH), weighedToday = false))
        assertTrue(Reminders.shouldNotify(ReminderKind.WEIGH_IN, emptySet(), weighedToday = false))
        assertFalse(Reminders.shouldNotify(ReminderKind.WEIGH_IN, emptySet(), weighedToday = true))
    }
}
