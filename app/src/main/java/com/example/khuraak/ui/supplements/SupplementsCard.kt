package com.example.khuraak.ui.supplements

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.StackItem
import kotlin.math.roundToInt

/** Today's supplements: + scoop for protein powders, a tick and streak for daily ones. */
@Composable
fun SupplementsCard(
    stack: List<StackItem>,
    taken: Set<String>,
    servings: (StackItem) -> Double,
    streak: (String) -> Int,
    onAddServing: (StackItem) -> Unit,
    onRemoveServing: (StackItem) -> Unit,
    onToggle: (String) -> Unit,
    onEdit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Supplements", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Edit") }
        }
        stack.forEach { item ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.hasCalories) {
                    val n = servings(item)
                    val p = (item.perServing!!.proteinG * n).roundToInt()
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        Text(
                            if (n == 0.0) "Not logged today"
                            else "${fmt(n)} ${item.type.serving}${if (n == 1.0) "" else "s"} · +$p g protein",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (n > 0) colors.secondary else colors.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                    if (n > 0) OutlinedButton(onClick = { onRemoveServing(item) }) { Text("−") }
                    FilledTonalButton(onClick = { onAddServing(item) }) { Text("+ ${item.type.serving}") }
                } else {
                    val on = item.id in taken
                    val days = streak(item.id)
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        Text(
                            when {
                                days >= 2 -> "🔥 $days days in a row"
                                on -> "Taken today"
                                else -> "Not ticked today"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (on) colors.secondary else colors.onSurfaceVariant.copy(alpha = 0.65f),
                        )
                    }
                    FilterChip(selected = on, onClick = { onToggle(item.id) }, label = { Text(if (on) "✓ Taken" else "Tick") })
                }
            }
        }
    }
}

/** Shown on Today until the user sets up supplements or dismisses it. */
@Composable
fun SupplementsPrompt(onSetUp: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.secondary.copy(alpha = 0.12f))
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Take whey, creatine or other supplements? Add them for one-tap logging.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onBackground, modifier = Modifier.weight(1f))
        TextButton(onClick = onSetUp) { Text("Add") }
        TextButton(onClick = onDismiss) { Text("✕") }
    }
}

private fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)
