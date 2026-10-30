package com.example.khuraak.ui.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.TrendPoint
import java.time.LocalDate

/** Ask for today's weight, prefilled with the last one. */
@Composable
fun WeightDialog(initialKg: Double?, onSave: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initialKg?.let { "%.1f".format(it) } ?: "") }
    val kg = text.replace(',', '.').toDoubleOrNull()
    val valid = kg != null && kg in 30.0..250.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Today's weight") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5) },
                    label = { Text("kg") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = text.isNotEmpty() && !valid,
                )
                Text(
                    "Weigh yourself in the morning, after the toilet and before eating. Daily ups and downs are " +
                        "normal; Khuraak follows the trend.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { kg?.let(onSave) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Small card for the Today screen. */
@Composable
fun WeightCard(
    trend: List<TrendPoint>,
    onLog: (Double) -> Unit,
    onProgress: () -> Unit,
    /** Open the weight box straight away (came from the weigh-in reminder). */
    ask: Boolean = false,
    onAsked: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    var asking by remember { mutableStateOf(false) }
    LaunchedEffect(ask) { if (ask) { asking = true; onAsked() } }
    val today = trend.lastOrNull()?.takeIf { it.date == LocalDate.now() }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant)
            .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Weight", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
            Text(
                if (today != null) "%.1f kg today · trend %.1f kg".format(today.kg, today.trendKg)
                else "Not weighed in today",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        TextButton(onClick = { asking = true }) { Text(if (today != null) "Edit" else "Log") }
        TextButton(onClick = onProgress) { Text("Progress ›") }
    }
    if (asking) {
        WeightDialog(
            initialKg = trend.lastOrNull()?.kg,
            onSave = { onLog(it); asking = false },
            onDismiss = { asking = false },
        )
    }
}
