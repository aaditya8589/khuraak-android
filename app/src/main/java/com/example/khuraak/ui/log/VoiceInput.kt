package com.example.khuraak.ui.log

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.Dish
import com.example.khuraak.domain.OilLevel
import com.example.khuraak.domain.Portion
import com.example.khuraak.domain.VoiceItem
import com.example.khuraak.domain.VoiceResult
import kotlin.math.roundToInt

/**
 * Returns a function that opens the phone's speech recogniser (Google's, so no
 * microphone permission is needed) and hands back what it heard.
 */
@Composable
fun rememberVoiceInput(onHeard: (List<String>) -> Unit, onError: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val heard = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
            if (heard.isEmpty()) onError("Didn't catch that. Try again, a little slower.") else onHeard(heard)
        }
        // Cancelled: nothing to do.
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what you ate, e.g. \"do roti aur ek katori dal\"")
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            onError("Voice input isn't available on this phone. Update the Google app to use it.")
        }
    }
}

/** Shows what Khuraak understood; the user removes anything wrong and adds the rest. */
@Composable
fun VoiceConfirmDialog(
    result: VoiceResult,
    gramsFor: (Dish, Double) -> Double,
    onAdd: (List<VoiceItem>) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val items = remember(result) { mutableStateListOf(*result.items.toTypedArray()) }
    val colors = MaterialTheme.colorScheme
    fun grams(v: VoiceItem) = v.grams ?: gramsFor(v.dish, v.quantity)
    val total = items.sumOf { Portion.nutrients(it.dish, grams(it), OilLevel.NORMAL).kcal }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (items.isEmpty()) "Couldn't find those dishes" else "Add these?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Heard: \"${result.heard}\"", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface.copy(alpha = 0.6f), modifier = Modifier.padding(bottom = 8.dp))
                items.forEachIndexed { index, v ->
                    val g = grams(v)
                    val n = Portion.nutrients(v.dish, g, OilLevel.NORMAL)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant).padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(v.dish.name + if (v.guessed) " (best guess)" else "",
                                style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                            Text(
                                (if (v.grams != null) "${g.roundToInt()} g" else Portion.describe(v.quantity, v.dish.unit, g)) +
                                    " · ${n.kcal.roundToInt()} kcal · ${n.proteinG.roundToInt()} g protein",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                        TextButton(onClick = { items.removeAt(index) }) { Text("✕") }
                    }
                }
                if (result.unmatched.isNotEmpty()) {
                    Text("Not found: ${result.unmatched.joinToString(", ")}. Add those from search.",
                        style = MaterialTheme.typography.bodyMedium, color = colors.error,
                        modifier = Modifier.padding(top = 8.dp))
                }
                if (items.isNotEmpty()) {
                    Text("Total about ${total.roundToInt()} kcal. Oil is counted as normal; for light or rich oil, add that dish from search instead.",
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        },
        confirmButton = {
            if (items.isNotEmpty()) TextButton(onClick = { onAdd(items.toList()) }) { Text("Add ${items.size}") }
            else TextButton(onClick = onRetry) { Text("Try again") }
        },
        dismissButton = {
            Row {
                if (items.isNotEmpty()) TextButton(onClick = onRetry) { Text("Say again") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
