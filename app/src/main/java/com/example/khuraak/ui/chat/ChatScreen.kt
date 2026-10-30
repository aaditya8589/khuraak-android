package com.example.khuraak.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.ChatMessage
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.RecipeSuggestion
import kotlin.math.roundToInt

private val QUICK = listOf(
    "Something chatpata", "Meetha craving", "Chocolate craving", "Crunchy snack",
    "High-protein snack", "Light dinner", "Thanda kuch", "Quick breakfast",
)

@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    logSlot: MealSlot,
    onSend: (String) -> Unit,
    onAskAi: (String) -> Unit,
    onLog: (RecipeSuggestion) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex) }

    Column(modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Today") }
            Text("Ask Khuraak", style = MaterialTheme.typography.titleLarge, color = colors.onBackground,
                modifier = Modifier.weight(1f))
            TextButton(onClick = onClear) { Text("New chat") }
        }

        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            items(messages, key = { it.id }) { m ->
                when (m) {
                    is ChatMessage.User -> UserBubble(m.text)
                    is ChatMessage.Bot -> BotBubble(m, logSlot, onAskAi, onLog)
                }
            }
        }

        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QUICK.forEach { q -> AssistChip(onClick = { onSend(q) }, label = { Text(q) }) }
        }
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input, onValueChange = { input = it.take(300) },
                placeholder = { Text("e.g. kuch chatpata, low cal") },
                modifier = Modifier.weight(1f), maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank()) { onSend(input); input = "" } }),
            )
            Button(onClick = { onSend(input); input = "" }, enabled = input.isNotBlank(),
                modifier = Modifier.padding(start = 8.dp)) { Text("Send") }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = colors.onPrimary,
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(colors.primary).padding(horizontal = 14.dp, vertical = 10.dp))
    }
}

@Composable
private fun BotBubble(m: ChatMessage.Bot, logSlot: MealSlot, onAskAi: (String) -> Unit, onLog: (RecipeSuggestion) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (m.loading) CircularProgressIndicator(Modifier.size(18.dp).padding(end = 2.dp), strokeWidth = 2.dp)
            Text(m.text, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = if (m.loading) 8.dp else 0.dp).clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceVariant).padding(horizontal = 14.dp, vertical = 10.dp))
        }
        m.suggestions.forEach { RecipeCard(it, m.fromAi, logSlot, onLog) }
        if (m.askAiQuery != null && m.suggestions.isNotEmpty()) {
            TextButton(onClick = { onAskAi(m.askAiQuery) }) { Text("Not what you wanted? Ask AI instead") }
        }
    }
}

@Composable
private fun RecipeCard(s: RecipeSuggestion, fromAi: Boolean, logSlot: MealSlot, onLog: (RecipeSuggestion) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val r = s.recipe
    var logged by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceVariant).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(r.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
        val portion = if (s.servings == 1.0) r.serving else "${"%.1f".format(s.servings)} × ${r.serving}"
        Text("$portion · ${s.nutrients.kcal.roundToInt()} kcal · ${s.nutrients.proteinG.roundToInt()} g protein",
            style = MaterialTheme.typography.bodyMedium, color = colors.primary)
        Text(s.why, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.8f))
        Text("Ingredients", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp))
        r.ingredients.forEach { i ->
            Text("• ${i.name}, ${(i.grams * s.servings).roundToInt()} g", style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant)
        }
        if (r.extras.isNotEmpty()) {
            Text("+ ${r.extras.joinToString(", ")}", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f))
        }
        if (r.tip.isNotBlank()) {
            Text(r.tip, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f))
        }
        if (fromAi) {
            Text("AI idea · calories worked out by Khuraak from IFCT values for these ingredients",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant.copy(alpha = 0.55f))
        }
        Text("Grams are raw (dry dal, soya and rice before cooking).", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.55f))
        TextButton(onClick = { onLog(s); logged = true }, enabled = !logged) {
            Text(if (logged) "Logged ✓" else "I'll eat this: log to ${logSlot.label.lowercase()}")
        }
    }
}
