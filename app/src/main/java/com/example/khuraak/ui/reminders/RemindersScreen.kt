package com.example.khuraak.ui.reminders

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.khuraak.domain.ReminderKind
import com.example.khuraak.domain.ReminderSettings
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val TIME = DateTimeFormatter.ofPattern("h:mm a")

@Composable
fun RemindersScreen(
    settings: ReminderSettings,
    onChange: (ReminderSettings) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    fun hasPermission() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var permitted by remember { mutableStateOf(hasPermission()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permitted = granted
        if (granted) onChange(settings.copy(enabled = true))
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text("Reminders", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Text("A gentle nudge only when you need it: if a meal isn't logged by its time, or you haven't weighed " +
            "in today. Logged already? No notification.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.75f))

        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Reminders", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Switch(checked = settings.enabled && permitted, onCheckedChange = { on ->
                if (on && !hasPermission()) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                else onChange(settings.copy(enabled = on))
            })
        }
        if (settings.enabled && !permitted) {
            Text("Notifications are off for Khuraak. Turn the switch on again and allow them, or enable them in " +
                "Settings → Apps → Khuraak → Notifications.",
                style = MaterialTheme.typography.bodyMedium, color = colors.error)
        }

        if (settings.enabled && permitted) {
            ReminderKind.entries.forEach { kind ->
                val t = settings.time(kind)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(kind.label, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                        Text(
                            when (kind) {
                                ReminderKind.WEIGH_IN -> "If you haven't weighed in yet"
                                ReminderKind.SUPPLEMENTS -> "If creatine or other daily ones aren't ticked"
                                else -> "If it's not logged yet"
                            },
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                    TextButton(enabled = t != null, onClick = {
                        val cur = t ?: ReminderSettings.suggested(kind)
                        TimePickerDialog(context, { _, h, m ->
                            onChange(settings.copy(times = settings.times + (kind to LocalTime.of(h, m))))
                        }, cur.hour, cur.minute, false).show()
                    }) {
                        Text((t ?: ReminderSettings.suggested(kind)).format(TIME).lowercase())
                    }
                    Switch(checked = t != null, onCheckedChange = { on ->
                        val newTime = if (on) ReminderSettings.suggested(kind) else null
                        onChange(settings.copy(times = settings.times + (kind to newTime)))
                    })
                }
            }
            Text("On a sleeping phone a reminder can arrive a few minutes late. If reminders don't come at all, " +
                "allow Khuraak to run in the background: Settings → Battery → Khuraak → Allow.",
                style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.55f))
        }
    }
}
