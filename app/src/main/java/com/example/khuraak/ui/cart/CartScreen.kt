package com.example.khuraak.ui.cart

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.khuraak.domain.CartItem
import com.example.khuraak.domain.CartScore
import com.example.khuraak.domain.CartSource
import com.example.khuraak.domain.GroceryKind
import com.example.khuraak.domain.OcrLine
import com.example.khuraak.ui.scan.scanProductBarcode
import kotlin.math.roundToInt

@Composable
fun CartScreen(
    items: List<CartItem>,
    score: CartScore?,
    todayTips: List<String>,
    note: String?,
    busy: Boolean,
    onScreenshot: (List<OcrLine>) -> Unit,
    onBarcode: (String) -> Unit,
    onTyped: (String) -> Boolean,
    onError: (String) -> Unit,
    onCount: (String, Int) -> Unit,
    onRemove: (String) -> Unit,
    onCorrect: (id: String, packG: Double, kcal: Double, protein: Double, sugar: Double?) -> Unit,
    onClear: () -> Unit,
    overlayAvailable: Boolean,
    overlayConsent: Boolean,
    overlayEnabled: Boolean,
    onAgreeOverlay: () -> Unit,
    onOverlaySettings: () -> Unit,
    bubbleReport: () -> String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var typed by remember { mutableStateOf("") }
    var reading by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CartItem?>(null) }
    var explaining by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            reading = true
            readCartScreenshot(context, uri,
                onLines = { reading = false; onScreenshot(it) },
                onError = { reading = false; onError(it) })
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Today") }
        Text("Cart check", style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Text("Score your Blinkit, Zepto or Instamart cart against your goal before you pay.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f))

        val clipboard = LocalClipboardManager.current
        var copied by remember { mutableStateOf(false) }
        if (overlayAvailable) {
            OverlayCard(overlayConsent, overlayEnabled, onTurnOn = {
                if (overlayConsent) onOverlaySettings() else explaining = true
            }, onSettings = onOverlaySettings, onCopyReport = {
                clipboard.setText(AnnotatedString(bubbleReport())); copied = true
            }, copied = copied)
        }

        Button(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            enabled = !reading,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text(if (reading) "Reading your cart…" else "📷  Upload cart screenshot", style = MaterialTheme.typography.titleMedium) }
        Text("Open your cart in Blinkit, Zepto or Instamart, take a screenshot, then tap above and pick it from your gallery.",
            style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.6f))
        OutlinedButton(
            onClick = { scanProductBarcode(context, onBarcode, onError) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text(if (busy) "Looking up…" else "Scan a barcode (in a shop)") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it }, singleLine = true,
                placeholder = { Text("Or type: paneer 200 g, coke 750 ml") },
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { if (typed.isNotBlank() && onTyped(typed)) typed = "" }) { Text("Add") }
        }
        note?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(colors.tertiary.copy(alpha = 0.15f)).padding(12.dp))
        }

        when {
            score != null -> ScoreCard(score, todayTips)
            items.isNotEmpty() -> Text(
                "Add a few more items to get a score. Oil, atta, rice, sugar and masala aren't scored, since they last for weeks.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f))
            else -> Text(
                "How it works: open your cart in the delivery app, take a screenshot, and pick it here. The phone reads it " +
                    "(nothing is uploaded). In a shop, scan barcodes instead.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.7f))
        }

        if (items.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("In your cart (${items.size})", style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground, modifier = Modifier.weight(1f))
                TextButton(onClick = onClear) { Text("Clear") }
            }
            items.forEach { ItemRow(it, onCount, onRemove, onEdit = { editing = it }) }
            Text("Numbers look off? Tap an item and enter the values from its pack label.",
                style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.55f))
            Text("The cart clears when you leave this screen. Sizes marked \"typical\" weren't in the cart text, so a usual pack size is used. Values for items you " +
                "didn't scan are typical figures for that kind of food.",
                style = MaterialTheme.typography.bodySmall, color = colors.onBackground.copy(alpha = 0.55f))
        }
    }

    if (explaining) {
        OverlayDisclosure(onAgree = { explaining = false; onAgreeOverlay() }, onDismiss = { explaining = false })
    }

    editing?.let { item ->
        LabelDialog(item, onSave = { pack, kcal, protein, sugar ->
            onCorrect(item.id, pack, kcal, protein, sugar); editing = null
        }, onDismiss = { editing = null })
    }
}

/** Live score inside Zepto, Blinkit and Instamart. */
@Composable
private fun OverlayCard(
    consent: Boolean, enabled: Boolean, onTurnOn: () -> Unit, onSettings: () -> Unit,
    onCopyReport: () -> Unit, copied: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.primary.copy(alpha = 0.12f)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(if (consent && enabled) "Cart bubble is on" else "Score carts right inside Zepto",
            style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
        Text(
            if (consent && enabled) "Open your cart in Zepto, Blinkit or Instamart and a Khuraak score bubble appears. " +
                "Tap it for swaps; it updates as you change the cart."
            else "A small Khuraak bubble shows your cart's score and swaps while you shop in Zepto, Blinkit or " +
                "Instamart. No screenshots needed.",
            style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.75f),
        )
        if (consent && enabled) Row {
            TextButton(onClick = onSettings) { Text("Turn off in Settings") }
            TextButton(onClick = onCopyReport) { Text(if (copied) "Report copied" else "Copy bubble report") }
        }
        else TextButton(onClick = onTurnOn) { Text(if (consent) "Finish turning it on ›" else "Turn on ›") }
    }
}

/** Shown before sending the user to Accessibility settings (Google Play's prominent disclosure). */
@Composable
private fun OverlayDisclosure(onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Let Khuraak read your grocery cart?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("To score your cart inside Zepto, Blinkit and Instamart (Swiggy), Khuraak uses Android's " +
                    "Accessibility service to read the text on those apps' cart screens: product names, pack sizes " +
                    "and quantities.")
                Text("• It only works in those three apps, and the bubble only appears on cart screens.")
                Text("• Everything stays on your phone. What it reads isn't uploaded, saved or shared.")
                Text("• Khuraak never taps, adds or removes anything. You make every change yourself.")
                Text("• You can turn it off any time in Settings → Accessibility.")
                Text("Next, Android opens Accessibility settings. Find \"Khuraak cart score\" (it may be under " +
                    "\"Downloaded apps\" or \"Installed apps\") and turn it on.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onAgree) { Text("I agree, turn it on") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

@Composable
private fun LabelDialog(item: CartItem, onSave: (Double, Double, Double, Double?) -> Unit, onDismiss: () -> Unit) {
    fun fmt(d: Double) = if (d % 1.0 == 0.0) d.toInt().toString() else "%.1f".format(d)
    var pack by remember { mutableStateOf(fmt(item.packG)) }
    var kcal by remember { mutableStateOf(fmt(item.per100g.kcal)) }
    var protein by remember { mutableStateOf(fmt(item.per100g.proteinG)) }
    var sugar by remember { mutableStateOf(if (item.kind == GroceryKind.TREAT) fmt(item.addedSugarPer100g) else "") }
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()
    val valid = num(pack)?.let { it in 1.0..20000.0 } == true && num(kcal)?.let { it in 0.0..900.0 } == true &&
        num(protein)?.let { it in 0.0..100.0 } == true && (sugar.isBlank() || num(sugar)?.let { it in 0.0..100.0 } == true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("From the pack label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, style = MaterialTheme.typography.bodyMedium)
                LabelField(pack, { pack = it }, "Pack size (g or ml)")
                LabelField(kcal, { kcal = it }, "Energy, kcal per 100 g")
                LabelField(protein, { protein = it }, "Protein, g per 100 g")
                LabelField(sugar, { sugar = it }, "Added sugar, g per 100 g (optional)")
                Text("Use the per 100 g column. If the label shows kJ only, divide by 4.2.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                onSave(num(pack)!!, num(kcal)!!, num(protein)!!, num(sugar))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun LabelField(value: String, onChange: (String) -> Unit, label: String) =
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }.take(6)) },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )

@Composable
private fun ScoreCard(s: CartScore, todayTips: List<String>) {
    val colors = MaterialTheme.colorScheme
    val accent = when {
        s.score >= 70 -> colors.secondary
        s.score >= 50 -> colors.tertiary
        else -> colors.error
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surfaceVariant).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${s.score}", style = MaterialTheme.typography.displayLarge, color = accent)
            Text(" / 100", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp))
            Text(s.grade, style = MaterialTheme.typography.titleMedium, color = accent,
                modifier = Modifier.weight(1f).padding(bottom = 10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
        Text(s.headline, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
        Text("Protein: ${s.proteinG} g, about ${"%.1f".format(s.proteinDays)} days of your target · " +
            "%,d kcal scored".format(s.scoredKcal),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.75f))

        val max = mapOf("Protein for your goal" to 40, "Snack share" to 35, "Added sugar" to 15, "Whole foods" to 10)
        s.parts.forEach { (label, pts) ->
            val m = max[label] ?: 10
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f))
                Text("$pts / $m", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            LinearProgressIndicator(progress = { pts.toFloat() / m },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = accent, trackColor = accent.copy(alpha = 0.18f))
        }

        if (todayTips.isNotEmpty()) {
            Text("For today", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp))
            todayTips.forEach { Bullet(it, colors.onSurfaceVariant) }
        }
        if (s.swaps.isNotEmpty()) {
            Text("Swaps that help most", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp))
            s.swaps.forEach { Bullet(it.text, colors.onSurfaceVariant) }
        }
        if (s.adds.isNotEmpty()) {
            Text("Add for protein", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp))
            s.adds.forEach { Bullet(it, colors.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Bullet(text: String, color: Color) =
    Text("• $text", style = MaterialTheme.typography.bodyMedium, color = color)

@Composable
private fun ItemRow(i: CartItem, onCount: (String, Int) -> Unit, onRemove: (String) -> Unit, onEdit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val pantry = i.kind == GroceryKind.PANTRY
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = 8.dp)) {
            Text(i.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant, maxLines = 2)
            val size = "${i.packG.roundToInt()} g" + if (i.sizeGuessed) " (typical)" else ""
            val tag = when {
                pantry -> " · pantry, not scored"
                i.fromLabel -> " · label values"
                i.kind == GroceryKind.TREAT -> " · treat"
                else -> ""
            }
            Text(
                if (pantry) size + tag
                else "$size · ${i.total.kcal.roundToInt()} kcal · ${i.total.proteinG.roundToInt()} g protein$tag",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
        TextButton(onClick = { onCount(i.id, -1) }) { Text("−") }
        Text("${i.count}", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
        TextButton(onClick = { onCount(i.id, 1) }) { Text("+") }
        TextButton(onClick = { onRemove(i.id) }) { Text("✕") }
    }
}
