package com.example.khuraak.ui.progress

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Adaptive
import com.example.khuraak.domain.DayIntake
import com.example.khuraak.domain.Suggestion
import com.example.khuraak.domain.TrendPoint
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    trend: List<TrendPoint>,
    week: List<DayIntake>,
    suggestion: Suggestion?,
    losingTooFast: Boolean,
    maintenanceOverride: Int?,
    formulaMaintenance: Int?,
    onLogWeight: (Double) -> Unit,
    onRemoveWeighIn: (LocalDate) -> Unit,
    onApply: (Int) -> Unit,
    onReset: () -> Unit,
    onWeekReport: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val today = LocalDate.now()
    var asking by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Today") }
        Text("Progress", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)

        // Trend summary + chart
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surfaceVariant).padding(16.dp)) {
            val last = trend.lastOrNull()
            val weekly = Adaptive.weeklyChangeKg(trend, today)
            Text(last?.let { "%.1f kg".format(it.trendKg) } ?: "No weigh-ins yet",
                style = MaterialTheme.typography.headlineSmall, color = colors.onSurfaceVariant)
            Text(
                when {
                    last == null -> "Log your weight to start your trend."
                    weekly == null -> "Trend weight. Keep weighing in to see your weekly change."
                    abs(weekly) < 0.05 -> "Trend weight · steady"
                    weekly < 0 -> "Trend weight · down %.2f kg a week".format(-weekly)
                    else -> "Trend weight · up %.2f kg a week".format(weekly)
                },
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
            val recent = trend.filter { !it.date.isBefore(today.minusDays(30)) }
            if (recent.size >= 2) {
                WeightChart(recent, today, Modifier.fillMaxWidth().height(160.dp).padding(top = 12.dp))
                Text("Dots are daily weigh-ins; the line is your trend (last 30 days).",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = 0.6f))
            }
            TextButton(onClick = { asking = true }) { Text("Log weight") }
        }

        if (losingTooFast) {
            Text(
                "You're losing more than 1% of your body weight a week. That's fast enough to cost muscle. " +
                    "Consider eating a little more.",
                style = MaterialTheme.typography.bodyMedium, color = colors.error,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(colors.error.copy(alpha = 0.10f)).padding(14.dp),
            )
        }

        // Last 7 days of food
        val last7 = week.filter { !it.date.isBefore(today.minusDays(6)) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Last 7 days", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onWeekReport) { Text("Weekly reports ›") }
            }
            if (last7.isEmpty()) {
                Text("No meals logged this week.", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f))
            } else {
                Text(
                    "Average %,d kcal and %d g protein a day · %d of 7 days logged".format(
                        last7.map { it.kcal }.average().roundToInt(),
                        last7.map { it.proteinG }.average().roundToInt(), last7.size),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
        }

        // Check-in
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.primary.copy(alpha = 0.10f)).padding(16.dp)) {
            Text("Maintenance check-in", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            when (suggestion) {
                is Suggestion.Update -> {
                    Text(suggestion.message, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground)
                    Text("Change maintenance from %,d to %,d kcal.".format(suggestion.currentKcal, suggestion.newKcal),
                        style = MaterialTheme.typography.titleMedium, color = colors.primary,
                        modifier = Modifier.padding(top = 8.dp))
                    Button(onClick = { onApply(suggestion.newKcal) }, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Update my targets")
                    }
                }
                is Suggestion.OnTrack -> Text(suggestion.message, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground)
                is Suggestion.NotYet -> Text(suggestion.message, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground.copy(alpha = 0.8f))
                null -> {}
            }
            if (maintenanceOverride != null) {
                Text(
                    "Your maintenance is %,d kcal, learned from your weight trend%s.".format(maintenanceOverride,
                        formulaMaintenance?.let { " (the formula said %,d)".format(it) } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 10.dp),
                )
                OutlinedButton(onClick = onReset, modifier = Modifier.padding(top = 6.dp)) { Text("Go back to the formula") }
            }
        }

        // Weigh-in history
        if (trend.isNotEmpty()) {
            Text("Weigh-ins", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            trend.reversed().take(30).forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant)
                        .padding(start = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(p.date.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                        style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    Text("%.1f kg".format(p.kg), style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                    TextButton(onClick = { onRemoveWeighIn(p.date) }) { Text("✕") }
                }
            }
        }
    }

    if (asking) {
        WeightDialog(trend.lastOrNull()?.kg, onSave = { onLogWeight(it); asking = false }, onDismiss = { asking = false })
    }
}

@Composable
private fun WeightChart(points: List<TrendPoint>, today: LocalDate, modifier: Modifier) {
    val dot = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val line = MaterialTheme.colorScheme.primary
    val start = points.first().date
    val days = ChronoUnit.DAYS.between(start, today).coerceAtLeast(1).toFloat()
    val values = points.flatMap { listOf(it.kg, it.trendKg) }
    val lo = values.min() - 0.5
    val hi = values.max() + 0.5
    Canvas(modifier) {
        fun x(d: LocalDate) = ChronoUnit.DAYS.between(start, d) / days * size.width
        fun y(kg: Double) = ((hi - kg) / (hi - lo) * size.height).toFloat()
        points.forEach { drawCircle(dot, radius = 3.dp.toPx(), center = Offset(x(it.date), y(it.kg))) }
        val path = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) path.moveTo(x(p.date), y(p.trendKg)) else path.lineTo(x(p.date), y(p.trendKg))
        }
        drawPath(path, line, style = Stroke(width = 2.5.dp.toPx()))
    }
}
