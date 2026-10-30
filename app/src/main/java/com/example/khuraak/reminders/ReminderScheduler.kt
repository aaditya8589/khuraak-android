package com.example.khuraak.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.khuraak.data.ReminderStore
import com.example.khuraak.domain.Reminders
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Keeps one alarm set for the next reminder. Uses an inexact alarm that may run a few minutes
 * late on a sleeping phone, which is fine for a nudge and needs no special permission.
 */
object ReminderScheduler {
    const val CHANNEL = "reminders"
    const val EXTRA_KIND = "kind"

    fun reschedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = alarmIntent(context, null)
        am.cancel(pending)
        val (kind, at) = Reminders.next(ReminderStore(context).load(), LocalDateTime.now()) ?: return
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, alarmIntent(context, kind.name))
    }

    private fun alarmIntent(context: Context, kind: String?): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
        if (kind != null) i.putExtra(EXTRA_KIND, kind)
        return PendingIntent.getBroadcast(context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Meal and weigh-in reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Only when a meal isn't logged yet, or you haven't weighed in today"
            },
        )
    }

    const val ACTION_FIRE = "com.khuraak.app.REMINDER"
}
