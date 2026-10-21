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
        PortionDialog(dish, gramsFor, onDismiss = { picked = null }) { qty, unit, grams, oil, _ ->
            picked = null
            onAdd(dish, qty, unit, grams, oil)
        }
    }
}
