package com.example.khuraak.ui.supplements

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.StackItem
import com.example.khuraak.domain.SupplementType
import kotlin.math.roundToInt

@Composable
fun SupplementsScreen(
    stack: List<StackItem>,
    onChange: (List<StackItem>) -> Unit,
    onReminders: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<StackItem?>(null) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Today") }
        Text("My supplements", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Text("Pick what you take. Protein powders and gainers count toward your calories and protein when you log a " +
            "scoop; the rest are a daily tick with a streak.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.75f))

        SupplementType.entries.forEach { type ->
            val item = stack.firstOrNull { it.type == type }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item?.name ?: type.label, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                        val n = item?.perServing ?: type.perServing
                        Text(
                            if (n != null) "1 ${type.serving} (${(item?.servingG ?: type.servingG).roundToInt()} g): " +
                                "${n.kcal.roundToInt()} kcal, ${n.proteinG.roundToInt()} g protein"
                            else "Daily tick and streak",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                    Switch(checked = item != null, onCheckedChange = { on ->
                        onChange(if (on) stack + StackItem.of(type) else stack.filterNot { it.type == type })
                    })
                }
                if (item != null) {
                    if (type.note.isNotEmpty()) {
                        Text(type.note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                    }
                    TextButton(onClick = { editing = item }) {
                        Text(if (item.hasCalories) "Set name and label values" else "Set name or brand")
                    }
                }
            }
        }

        TextButton(onClick = onReminders) { Text("Remind me in the evening if I haven't ticked them ›") }
        Text("Khuraak doesn't recommend doses. Take what your label or doctor says, and check with a doctor if you " +
            "have a health condition. Fat burners and hormone boosters aren't included on purpose.",
            style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.55f))
    }

    editing?.let { item ->
        EditDialog(item, onSave = { updated -> onChange(stack.map { if (it.id == updated.id) updated else it }); editing = null },
            onDismiss = { editing = null })
    }
}

@Composable
private fun EditDialog(item: StackItem, onSave: (StackItem) -> Unit, onDismiss: () -> Unit) {
    fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)
    var name by remember { mutableStateOf(item.name) }
    var grams by remember { mutableStateOf(fmt(item.servingG)) }
    var kcal by remember { mutableStateOf(item.perServing?.let { fmt(it.kcal) } ?: "") }
    var protein by remember { mutableStateOf(item.perServing?.let { fmt(it.proteinG) } ?: "") }
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()
    val valid = name.isNotBlank() && (!item.hasCalories ||
        (num(grams)?.let { it in 1.0..300.0 } == true && num(kcal)?.let { it in 0.0..1500.0 } == true &&
            num(protein)?.let { it in 0.0..100.0 } == true))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.type.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name or brand") }, singleLine = true)
                if (item.hasCalories) {
                    Text("From your tub's label, for one ${item.type.serving}:", style = MaterialTheme.typography.bodySmall)
                    NumberBox(grams, { grams = it }, "${item.type.serving.replaceFirstChar { it.uppercase() }} size, g")
                    NumberBox(kcal, { kcal = it }, "Energy, kcal")
                    NumberBox(protein, { protein = it }, "Protein, g")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val n = item.perServing
                onSave(if (n == null) item.copy(name = name.trim()) else {
                    // Carbs and fat scale with the calories not from protein, so totals stay consistent.
                    val k = num(kcal)!!; val p = num(protein)!!
                    val rest = n.kcal - 4 * n.proteinG
                    val f = if (rest > 0) ((k - 4 * p).coerceAtLeast(0.0)) / rest else 0.0
                    item.copy(name = name.trim(), servingG = num(grams)!!,
                        perServing = Nutrients(k, p, n.carbsG * f, n.fatG * f, 0.0))
                })
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun NumberBox(value: String, onChange: (String) -> Unit, label: String) =
    OutlinedTextField(value, { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }.take(6)) },
        label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
