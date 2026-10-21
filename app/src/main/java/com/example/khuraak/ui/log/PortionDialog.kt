package com.example.khuraak.ui.log

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import com.example.khuraak.ui.components.NumberField
import com.example.khuraak.ui.components.OptionCard
import kotlin.math.roundToInt

/**
 * Pick how much of a dish: a count of its unit (roti, katori…) or grams, plus oil level.
 * Used for adding (defaults) and for editing a logged item (starts from what was logged, and
 * can move it to another meal).
 */
@Composable
fun PortionDialog(
    dish: Dish,
    gramsFor: (Dish, Double) -> Double,
    onDismiss: () -> Unit,
    initialCount: Double = 1.0,
    initialGrams: Double? = null,          // non-null: start in grams mode with this amount
    initialOil: OilLevel = OilLevel.NORMAL,
    confirmLabel: String = "Add",
    slot: MealSlot? = null,                // non-null: show meal choice (editing)
    onConfirm: (quantity: Double, unit: String, grams: Double, oil: OilLevel, slot: MealSlot?) -> Unit,
) {
    var count by remember { mutableDoubleStateOf(initialCount) }
    var useGrams by remember { mutableStateOf(initialGrams != null) }
    var gramsText by remember {
        mutableStateOf((initialGrams ?: gramsFor(dish, initialCount)).roundToInt().toString())
    }
    var oil by remember { mutableStateOf(initialOil) }
    var meal by remember { mutableStateOf(slot) }

    val grams = if (useGrams) gramsText.toDoubleOrNull() ?: 0.0 else gramsFor(dish, count)
    val n = Portion.nutrients(dish, grams, oil)
    val valid = grams in 1.0..3000.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dish.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!useGrams) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { if (count > 0.5) count -= 0.5 }) { Text("−") }
                        Text(
                            "${if (count % 1.0 == 0.0) count.toInt() else count} ${dish.unit}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        OutlinedButton(onClick = { if (count < 20) count += 0.5 }) { Text("+") }
                    }
                } else {
                    NumberField(gramsText, { gramsText = it }, "Amount", "g")
                }
                TextButton(onClick = {
                    if (!useGrams) gramsText = grams.roundToInt().toString()   // keep the same amount when switching
                    useGrams = !useGrams
                }) {
                    Text(if (useGrams) "Use ${dish.unit} instead" else "Enter grams instead")
                }
                if (dish.hasFat) {
                    Text("How much oil or ghee?", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OilLevel.entries.forEach { lvl ->
                            OptionCard(lvl.label, oil == lvl, { oil = lvl }, Modifier.weight(1f))
                        }
                    }
                }
                if (meal != null) {
                    Text("Meal", style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MealSlot.entries.forEach { s ->
                            FilterChip(selected = meal == s, onClick = { meal = s }, label = { Text(s.label) })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    Text("${n.kcal.roundToInt()} kcal", style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Text("${"%.1f".format(n.proteinG)} g protein · ${grams.roundToInt()} g",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        },
        confirmButton = {
            Button(enabled = valid, onClick = {
                if (useGrams) onConfirm(grams, "g", grams, oil, meal) else onConfirm(count, dish.unit, grams, oil, meal)
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
