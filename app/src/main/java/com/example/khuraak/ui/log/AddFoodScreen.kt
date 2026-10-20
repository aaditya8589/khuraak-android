package com.example.khuraak.ui.log

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.khuraak.ui.scan.scanProductBarcode
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.SavedMeal
import com.example.khuraak.domain.VoiceItem
import com.example.khuraak.domain.VoiceResult
import androidx.compose.ui.text.style.TextOverflow
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import com.example.khuraak.ui.components.NumberField
import com.example.khuraak.ui.components.OptionCard
import kotlin.math.roundToInt

@Composable
fun AddFoodScreen(
    slot: MealSlot,
    search: (String) -> List<Dish>,
    recentIds: Set<String>,
    gramsFor: (Dish, Double) -> Double,
    onAdd: (dish: Dish, quantity: Double, unit: String, grams: Double, oil: OilLevel) -> Unit,
    onBack: () -> Unit,
    onScanned: (String) -> Unit,
    savedMeals: List<SavedMeal>,
    onAddMeal: (SavedMeal) -> Unit,
    onDeleteMeal: (String) -> Unit,
    parseVoice: (List<String>) -> VoiceResult?,
    onAddVoice: (List<VoiceItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Dish?>(null) }
    val results = remember(query) { search(query) }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var scanError by remember { mutableStateOf<String?>(null) }
    var voice by remember { mutableStateOf<VoiceResult?>(null) }
    val listen = rememberVoiceInput(
        onHeard = { heard -> scanError = null; voice = parseVoice(heard) },
        onError = { scanError = it },
    )

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Today") }
        }
        Text("Add to ${slot.label.lowercase()}", style = MaterialTheme.typography.headlineSmall,
            color = colors.onBackground)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search: roti, dal, paneer…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { scanError = null; listen() },
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("🎤 Say it") }
            OutlinedButton(
                onClick = { scanError = null; scanProductBarcode(context, onScanned) { scanError = it } },
                modifier = Modifier.weight(1f).height(48.dp),
            ) { Text("Scan barcode") }
        }
        scanError?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.error, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
        if (results.isEmpty() && (query.isNotBlank() || savedMeals.isEmpty())) {
            Text(
                "No match yet. More home dishes are added regularly.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.6f),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            if (query.isBlank() && savedMeals.isNotEmpty()) {
                item(key = "my-meals") {
                    Text("My meals", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                }
                items(savedMeals, key = { "meal-" + it.id }) { meal ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(colors.primary.copy(alpha = 0.10f))
                            .clickable { onAddMeal(meal) }.padding(start = 16.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(meal.name, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                            Text(
                                "${meal.summary} · ${meal.nutrients.kcal.roundToInt()} kcal · " +
                                    "${meal.nutrients.proteinG.roundToInt()} g protein",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onBackground.copy(alpha = 0.7f),
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { onDeleteMeal(meal.id) }) { Text("✕") }
                    }
                }
                item(key = "all-dishes") {
                    Text("Dishes", style = MaterialTheme.typography.titleMedium, color = colors.onBackground,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
            items(results, key = { it.id }) { dish ->
                val n = Portion.nutrients(dish, gramsFor(dish, 1.0), OilLevel.NORMAL)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant)
                        .clickable { picked = dish }.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(dish.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f))
                        if (dish.id in recentIds) {
                            Text("Recent", style = MaterialTheme.typography.bodyMedium, color = colors.primary)
                        }
                    }
                    Text(
                        "1 ${dish.unit} · ${n.kcal.roundToInt()} kcal · ${"%.1f".format(n.proteinG)} g protein",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }

    voice?.let { r ->
        VoiceConfirmDialog(
            result = r,
            gramsFor = gramsFor,
            onAdd = { items -> voice = null; onAddVoice(items) },
            onRetry = { voice = null; listen() },
            onDismiss = { voice = null },
        )
    }

    picked?.let { dish ->
        PortionDialog(dish, gramsFor, onDismiss = { picked = null }) { qty, unit, grams, oil ->
            picked = null
            onAdd(dish, qty, unit, grams, oil)
        }
    }
}

@Composable
private fun PortionDialog(
    dish: Dish,
    gramsFor: (Dish, Double) -> Double,
    onDismiss: () -> Unit,
    onConfirm: (quantity: Double, unit: String, grams: Double, oil: OilLevel) -> Unit,
) {
    var count by remember { mutableDoubleStateOf(1.0) }
    var useGrams by remember { mutableStateOf(false) }
    var gramsText by remember { mutableStateOf(gramsFor(dish, 1.0).roundToInt().toString()) }
    var oil by remember { mutableStateOf(OilLevel.NORMAL) }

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
                TextButton(onClick = { useGrams = !useGrams }) {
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
                if (useGrams) onConfirm(grams, "g", grams, oil) else onConfirm(count, dish.unit, grams, oil)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
