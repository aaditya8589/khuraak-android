package com.example.khuraak.ui.progress

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.WeekReport
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val DAY = DateTimeFormatter.ofPattern("d MMM")

fun weekLabel(r: WeekReport): String = "${r.weekStart.format(DAY)} – ${r.weekEnd.format(DAY)}"

@Composable
fun WeekReportScreen(
    report: WeekReport,
    calorieTarget: Int,
    proteinTarget: Int,
    onWeek: (LocalDate) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val isCurrent = report.daysElapsed < 7

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onWeek(report.weekStart.minusWeeks(1)) }) { Text("‹") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isCurrent) "This week so far" else "Week report",
                    style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
                Text(weekLabel(report), style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground.copy(alpha = 0.6f))
            }
            TextButton(onClick = { onWeek(report.weekStart.plusWeeks(1)) }, enabled = !isCurrent) { Text("›") }
        }

        // Tip first: it's the one thing to act on
        Text(
            report.tip,
            style = MaterialTheme.typography.bodyLarge, color = colors.onPrimary,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.primary).padding(18.dp),
        )

        val elapsed = report.daysElapsed.coerceAtLeast(1)
        Stat("Days logged", "${report.daysLogged} of $elapsed",
            "Days with at least half your calories logged count as full days.")
        Stat("Average calories", report.avgKcal?.let { "%,d kcal".format(it) } ?: "–",
            "Target %,d · on target (±10%%) on %d day%s".format(calorieTarget, report.daysOnCalories,
                if (report.daysOnCalories == 1) "" else "s"))
        Stat("Average protein", report.avgProteinG?.let { "$it g" } ?: "–",
            "Target $proteinTarget g · reached on ${report.daysOnProtein} day${if (report.daysOnProtein == 1) "" else "s"}")
        Stat("Weight trend", report.weightChangeKg?.let {
            when {
                abs(it) < 0.05 -> "Steady"
                it < 0 -> "Down %.1f kg".format(-it)
                else -> "Up %.1f kg".format(it)
            }
        } ?: "–", if (report.weightChangeKg == null) "Weigh in a few times a week to see this." else "Change in your smoothed trend weight.")
        if (report.supplements.isNotEmpty()) {
            Stat("Supplements", report.supplements.joinToString(" · ") { (n, d) -> "${n.substringBefore(" (")} $d/$elapsed" },
                "Days you ticked each daily supplement.")
        }
        report.bestDay?.let {
            Stat("Best day", it.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                "Protein reached and calories closest to target.")
        }
    }
}

@Composable
private fun Stat(label: String, value: String, detail: String) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleMedium, color = colors.primary)
        }
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
    }
}

/** Monday card on Today. */
@Composable
fun WeekReportCard(report: WeekReport, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.primary.copy(alpha = 0.12f))
            .padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Last week, ${weekLabel(report)}", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text(
                "${report.daysLogged} days logged" + (report.avgKcal?.let { " · avg %,d kcal".format(it) } ?: "") +
                    (report.avgProteinG?.let { " · $it g protein" } ?: ""),
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f),
            )
        }
        TextButton(onClick = onOpen) { Text("See report ›") }
    }
}
