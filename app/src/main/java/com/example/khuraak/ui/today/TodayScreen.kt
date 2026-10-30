package com.example.khuraak.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
    onTargets: () -> Unit,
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
    onCart: () -> Unit,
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

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Today", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                    style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.6f))
            }
            TextButton(onClick = onCart) { Text("Cart") }
            TextButton(onClick = onTargets) { Text("Targets") }
            TextButton(onClick = onAccount) { Text(if (signedIn) "Account" else "Sign in") }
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

        // Calories
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.primary).padding(20.dp)) {
            Text(
                if (kcalLeft >= 0) "%,d".format(kcalLeft) else "%,d".format(-kcalLeft),
                style = MaterialTheme.typography.displayLarge, color = colors.onPrimary,
            )
            Text(if (kcalLeft >= 0) "kcal left today" else "kcal over your target",
                style = MaterialTheme.typography.titleMedium, color = colors.onPrimary)
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { (eaten.kcal / targets.calorieTarget).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = colors.onPrimary,
                trackColor = colors.onPrimary.copy(alpha = 0.25f),
            )
            Spacer(Modifier.height(6.dp))
            Text("Eaten %,d of %,d kcal".format(eaten.kcal.roundToInt(), targets.calorieTarget),
                style = MaterialTheme.typography.bodyMedium, color = colors.onPrimary.copy(alpha = 0.85f))
        }

        // Protein
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Protein", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f))
                Text("${eaten.proteinG.roundToInt()} / ${targets.proteinG} g",
                    style = MaterialTheme.typography.titleMedium, color = colors.secondary)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (eaten.proteinG / targets.proteinG).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = colors.secondary,
                trackColor = colors.secondary.copy(alpha = 0.2f),
            )
            if (proteinLeft > 0 && proteinIdeas.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "$proteinLeft g to go. Easy adds: " + proteinIdeas.joinToString(", ") { d ->
                        val p = Portion.nutrients(d, d.unitG, OilLevel.NORMAL).proteinG
                        "1 ${d.unit} ${d.name.lowercase()} (${p.roundToInt()} g)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                )
            } else if (proteinLeft <= 0) {
                Spacer(Modifier.height(8.dp))
                Text("Protein target reached. Nice work.", style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondary)
            }
        }

        WaterCard(waterMl, waterGoalMl, waterSuggestedMl, waterCustom, onWater, onWaterGoal,
            dark = androidx.compose.foundation.isSystemInDarkTheme())

        if (stack.isNotEmpty()) {
            com.example.khuraak.ui.supplements.SupplementsCard(stack, supplementsTaken, supplementServings, supplementStreak,
                onAddServing, onRemoveServing, onToggleSupplement, onSupplements)
        } else if (supplementPrompt && entries.isNotEmpty()) {
            com.example.khuraak.ui.supplements.SupplementsPrompt(onSupplements, onDismissSupplementPrompt)
        }

        WeightCard(trend, onLogWeight, onProgress, ask = askWeight, onAsked = onWeightAsked)

        // Cravings → healthy recipe chat
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.primary.copy(alpha = 0.12f))
                .clickable(onClick = onChat).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Craving something?", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                Text("Chatpata, meetha, crunchy… get a healthy recipe that fits your goal.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f))
            }
            Text("Ask ›", style = MaterialTheme.typography.titleMedium, color = colors.primary)
        }

        MealSlot.entries.forEach { slot ->
            MealSection(
                slot, entries.filter { it.slot == slot }, { onAdd(slot) }, onRemove,
                yesterday = yesterday.filter { it.slot == slot },
                onCopyYesterday = { onCopyYesterday(slot) },
                onSave = { name -> onSaveMeal(slot, name) },
                onEdit = { editing = it },
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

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
