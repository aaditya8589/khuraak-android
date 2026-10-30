package com.example.khuraak.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Water

private val WaterBlue = Color(0xFF26659C)       // 5.2:1 on the light card
private val WaterBlueDark = Color(0xFF8CC4F0)   // 8.3:1 on the dark card

/** Water today: glasses as drops, + glass, − to undo. */
@Composable
fun WaterCard(
    ml: Int,
    goalMl: Int,
    suggestedMl: Int,
    custom: Boolean,
    onAdd: (Int) -> Unit,
    onGoal: (Int?) -> Unit,
    dark: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        WaterGoalDialog(goalMl, suggestedMl, onSave = { onGoal(it); editing = false }, onDismiss = { editing = false })
    }
    val blue = if (dark) WaterBlueDark else WaterBlue
    val goalGlasses = Water.glasses(goalMl)
    val had = Water.glasses(ml)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Water", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f))
            Text("${Water.format(ml)} / ${Water.format(goalMl)} ✎", style = MaterialTheme.typography.titleMedium, color = blue,
                modifier = Modifier.clickable { editing = true })
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (ml.toFloat() / goalMl).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = blue, trackColor = blue.copy(alpha = 0.2f),
        )
        Spacer(Modifier.height(8.dp))
        // One drop per glass: filled for each glass had.
        Text(
            (1..goalGlasses).joinToString(" ") { if (it <= had) "💧" else "○" } +
                if (had > goalGlasses) "  +${had - goalGlasses}" else "",
            style = MaterialTheme.typography.bodyLarge, color = blue,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                when {
                    ml >= goalMl -> "Goal reached. Nice."
                    had == 0 -> "1 glass = ${Water.GLASS_ML} ml · tap the goal to change it"
                    else -> "${goalGlasses - had} more glass${if (goalGlasses - had == 1) "" else "es"} to go"
                },
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onAdd(-Water.GLASS_ML) }, enabled = ml > 0) { Text("−") }
            FilledTonalButton(onClick = { onAdd(Water.GLASS_ML) }) { Text("+ glass") }
        }
    }
}

/** Set your own daily goal in glasses, or go back to the suggested one. */
@Composable
private fun WaterGoalDialog(current: Int, suggested: Int, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var ml by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily water goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { ml = (ml - Water.GLASS_ML).coerceAtLeast(Water.MIN_CUSTOM_ML) }) { Text("−") }
                    Text("${Water.format(ml)}  (${Water.glasses(ml)} glasses)", style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                    OutlinedButton(onClick = { ml = (ml + Water.GLASS_ML).coerceAtMost(Water.MAX_CUSTOM_ML) }) { Text("+") }
                }
                Text("Suggested for you: ${Water.format(suggested)}, from your weight and workouts. Drink more in hot " +
                    "weather. If a doctor has told you to limit fluids, follow their advice.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(if (ml == suggested) null else ml) }) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(onClick = { onSave(null) }) { Text("Use suggested") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
