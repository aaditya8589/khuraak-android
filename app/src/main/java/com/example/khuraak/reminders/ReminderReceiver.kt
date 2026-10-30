package com.example.khuraak.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.khuraak.MainActivity
import com.example.khuraak.R
import com.example.khuraak.data.LogStore
import com.example.khuraak.data.ProfileStore
import com.example.khuraak.data.ReminderStore
import com.example.khuraak.data.WeightStore
import com.example.khuraak.data.SupplementStore
import com.example.khuraak.domain.ReminderKind
import com.example.khuraak.domain.Reminders
import java.time.LocalDate

/** Fires at reminder times (and after a restart or app update, to set the next alarm again). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_FIRE) {
            intent.getStringExtra(ReminderScheduler.EXTRA_KIND)
                ?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
                ?.let { remindIfNeeded(context, it) }
        }
        ReminderScheduler.reschedule(context)   // set the next one
    }

    private fun remindIfNeeded(context: Context, kind: ReminderKind) {
        if (!ReminderStore(context).load().enabled || ProfileStore(context).load() == null) return
        val today = LocalDate.now()
        val logged = LogStore(context).load(today).map { it.slot }.toSet()
        val weighed = WeightStore(context).all().any { it.date == today }
        val supplements = SupplementStore(context)
        val pending = com.example.khuraak.domain.Supplements.pending(supplements.stack(), supplements.taken(today)).map { it.name }
        if (!Reminders.shouldNotify(kind, logged, weighed, pending)) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        ReminderScheduler.ensureChannel(context)
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, kind.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(context, kind.ordinal + 1, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_khuraak)
            .setContentTitle(Reminders.title(kind))
            .setContentText(Reminders.body(kind, pending))
            .setStyle(NotificationCompat.BigTextStyle().bigText(Reminders.body(kind, pending)))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFY_BASE + kind.ordinal, n)
    }

    private companion object { const val NOTIFY_BASE = 4100 }
}
