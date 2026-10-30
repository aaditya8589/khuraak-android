package com.example.khuraak.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import com.example.khuraak.domain.Repeat
import com.example.khuraak.domain.EntryEdit
import com.example.khuraak.ui.log.PortionDialog
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.LogEntry
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import com.example.khuraak.domain.Targets
import com.example.khuraak.domain.TrendPoint
import com.example.khuraak.ui.progress.WeightCard
import com.example.khuraak.ui.progress.WeekReportCard
import com.example.khuraak.domain.WeekReport
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    date: LocalDate,
    targets: Targets,
    eaten: Nutrients,
    entries: List<LogEntry>,
    proteinIdeas: List<Dish>,
    onAdd: (MealSlot) -> Unit,
    onRemove: (String) -> Unit,
    onMenu: () -> Unit,
    onCart: () -> Unit,
    signedIn: Boolean,
    onAccount: () -> Unit,
    trend: List<TrendPoint>,
    onLogWeight: (Double) -> Unit,
    onProgress: () -> Unit,
    yesterday: List<LogEntry>,
    onCopyYesterday: (MealSlot) -> Unit,
    onSaveMeal: (MealSlot, String) -> Unit,
    weekCard: WeekReport?,
    onOpenWeek: (WeekReport) -> Unit,
    dishFor: (LogEntry) -> Dish,
    gramsFor: (Dish, Double) -> Double,
    onUpdate: (id: String, quantity: Double, unit: String, grams: Double, oil: OilLevel, slot: MealSlot?) -> Unit,
    reminderCard: Boolean,
    onReminders: () -> Unit,
    onDismissReminders: () -> Unit,
    askWeight: Boolean,
    onWeightAsked: () -> Unit,
    onChat: () -> Unit,
    waterMl: Int,
    waterGoalMl: Int,
    waterSuggestedMl: Int,
    waterCustom: Boolean,
    onWater: (Int) -> Unit,
    onWaterGoal: (Int?) -> Unit,
    stack: List<com.example.khuraak.domain.StackItem>,
    supplementsTaken: Set<String>,
    supplementServings: (com.example.khuraak.domain.StackItem) -> Double,
    supplementStreak: (String) -> Int,
    onAddServing: (com.example.khuraak.domain.StackItem) -> Unit,
    onRemoveServing: (com.example.khuraak.domain.StackItem) -> Unit,
    onToggleSupplement: (String) -> Unit,
    onSupplements: () -> Unit,
    supplementPrompt: Boolean,
    onDismissSupplementPrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf<LogEntry?>(null) }
    editing?.let { e ->
        val dish = remember(e.id) { dishFor(e) }
        PortionDialog(
            dish = dish, gramsFor = gramsFor, onDismiss = { editing = null },
            initialCount = EntryEdit.initialCount(e), initialGrams = EntryEdit.initialGrams(e),
            initialOil = e.oil, confirmLabel = "Save", slot = e.slot,
        ) { qty, unit, grams, oil, slot ->
            editing = null
            onUpdate(e.id, qty, unit, grams, oil, slot)
        }
    }
    val colors = MaterialTheme.colorScheme
    val kcalLeft = targets.calorieTarget - eaten.kcal.roundToInt()
    val proteinLeft = targets.proteinG - eaten.proteinG.roundToInt()

    Box(modifier.fillMaxSize()) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = onMenu, modifier = Modifier.padding(end = 4.dp)) {
                Text("☰", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
            }
            Column(Modifier.weight(1f)) {
                Text("Today", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.6f))
            }
            androidx.compose.material3.IconButton(onClick = onCart) {
                Text("🛒", style = MaterialTheme.typography.headlineSmall)
            }
        }

        if (!signedIn && entries.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(colors.tertiary.copy(alpha = 0.18f)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Your log is only on this phone. Sign in to back it up.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onBackground,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = onAccount) { Text("Back up") }
            }
        }

        weekCard?.let { WeekReportCard(it) { onOpenWeek(it) } }

        // 1. Calories and protein together, compact
        SummaryCard(kcalLeft, proteinLeft, eaten, targets, proteinIdeas)

        // 2. Meals: what people open the app for
        MealSlot.entries.forEach { slot ->
            MealSection(
                slot, entries.filter { it.slot == slot }, { onAdd(slot) }, onRemove,
                yesterday = yesterday.filter { it.slot == slot },
                onCopyYesterday = { onCopyYesterday(slot) },
                onSave = { name -> onSaveMeal(slot, name) },
                onEdit = { editing = it },
            )
        }

        // 3. Daily habits: water, supplements, reminders
        Text("Daily habits", style = MaterialTheme.typography.headlineSmall, color = colors.onBackground,
            modifier = Modifier.padding(top = 6.dp))
        WaterCard(waterMl, waterGoalMl, waterSuggestedMl, waterCustom, onWater, onWaterGoal,
            dark = androidx.compose.foundation.isSystemInDarkTheme())
        if (stack.isNotEmpty()) {
            com.example.khuraak.ui.supplements.SupplementsCard(stack, supplementsTaken, supplementServings, supplementStreak,
                onAddServing, onRemoveServing, onToggleSupplement, onSupplements)
        } else if (supplementPrompt && entries.isNotEmpty()) {
            com.example.khuraak.ui.supplements.SupplementsPrompt(onSupplements, onDismissSupplementPrompt)
        }
        // Offer reminders once the user has started logging.
        if (reminderCard && entries.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(colors.secondary.copy(alpha = 0.14f)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Want a nudge if you forget to log a meal?", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground, modifier = Modifier.weight(1f))
                TextButton(onClick = onReminders) { Text("Set up") }
                TextButton(onClick = onDismissReminders) { Text("✕") }
            }
        }

        // 4. Weight: once a day
        WeightCard(trend, onLogWeight, onProgress, ask = askWeight, onAsked = onWeightAsked)
        Spacer(Modifier.height(88.dp))   // room so the last meal isn't hidden under the Ask button
    }

    // Stays in place while Today scrolls underneath.
    androidx.compose.material3.ExtendedFloatingActionButton(
        onClick = onChat,
        icon = { Text("💬") },
        text = { Text("Ask Khuraak") },
        containerColor = colors.primary,
        contentColor = colors.onPrimary,
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
    )
    }
}

/** Calories left (big) and protein (beside it), with thin bars and one line of protein ideas. */
@Composable
private fun SummaryCard(kcalLeft: Int, proteinLeft: Int, eaten: Nutrients, targets: Targets, proteinIdeas: List<Dish>) {
    val colors = MaterialTheme.colorScheme
    val on = colors.onPrimary
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.primary).padding(18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text("%,d".format(kotlin.math.abs(kcalLeft)), style = MaterialTheme.typography.displayMedium, color = on)
                Text(if (kcalLeft >= 0) "kcal left" else "kcal over target", style = MaterialTheme.typography.titleSmall, color = on)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${eaten.proteinG.roundToInt()}/${targets.proteinG} g", style = MaterialTheme.typography.headlineSmall, color = on)
                Text("protein", style = MaterialTheme.typography.titleSmall, color = on)
            }
        }
        Spacer(Modifier.height(10.dp))
        Bar((eaten.kcal / targets.calorieTarget).toFloat(), on)
        Spacer(Modifier.height(6.dp))
        Bar((eaten.proteinG / targets.proteinG).toFloat(), on.copy(alpha = 0.75f))
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                proteinLeft <= 0 -> "Protein target reached. Nice work."
                proteinIdeas.isNotEmpty() -> "$proteinLeft g protein to go · try " + proteinIdeas.joinToString(" or ") { d ->
                    val p = Portion.nutrients(d, d.unitG, OilLevel.NORMAL).proteinG
                    "${d.name.lowercase()} (${p.roundToInt()} g)"
                }
                else -> "$proteinLeft g protein to go"
            } + " · eaten %,d of %,d kcal".format(eaten.kcal.roundToInt(), targets.calorieTarget),
            style = MaterialTheme.typography.bodySmall, color = on.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun Bar(fraction: Float, color: androidx.compose.ui.graphics.Color) =
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = color, trackColor = color.copy(alpha = 0.25f),
    )

@Composable
private fun SaveMealDialog(slot: MealSlot, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(Repeat.defaultName(slot)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save as my meal") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, singleLine = true,
                    label = { Text("Name") })
                Text("Add it again with one tap from Add food.", style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun MealSection(
    slot: MealSlot,
    items: List<LogEntry>,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    yesterday: List<LogEntry>,
    onCopyYesterday: () -> Unit,
    onSave: (String) -> Unit,
    onEdit: (LogEntry) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val kcal = items.sumOf { it.nutrients.kcal }.roundToInt()
    var naming by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(slot.label, style = MaterialTheme.typography.headlineSmall, color = colors.onBackground,
                modifier = Modifier.weight(1f))
            if (kcal > 0) {
                Text("$kcal kcal", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground.copy(alpha = 0.6f))
            }
            TextButton(onClick = onAdd) { Text("+ Add") }
        }
        if (items.isEmpty() && yesterday.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.08f)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Yesterday: " + yesterday.joinToString(", ") { it.dishName.lowercase() } +
                        " · ${yesterday.sumOf { it.nutrients.kcal }.roundToInt()} kcal",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onBackground.copy(alpha = 0.75f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onCopyYesterday) { Text("Same again") }
            }
        } else if (items.isEmpty()) {
            Text("Nothing logged yet", style = MaterialTheme.typography.bodyMedium,
                color = colors.onBackground.copy(alpha = 0.45f))
        }
        items.forEach { e ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant).padding(start = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).clickable { onEdit(e) }) {
                    Text(e.dishName, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                    Text(
                        Portion.describe(e.quantity, e.unit, e.grams) +
                            (if (e.oil.name != "NORMAL") " · ${e.oil.label.lowercase()} oil" else ""),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${e.nutrients.kcal.roundToInt()} kcal", style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                    Text("${"%.1f".format(e.nutrients.proteinG)} g protein", style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondary)
                }
                TextButton(onClick = { onRemove(e.id) }) { Text("✕") }
            }
        }
        if (items.size >= 2) {
            TextButton(onClick = { naming = true }, enabled = !saved) {
                Text(if (saved) "Saved to My meals" else "Save as my meal")
            }
        }
    }
    if (naming) {
        SaveMealDialog(slot, onSave = { onSave(it); naming = false; saved = true }, onDismiss = { naming = false })
    }
}
