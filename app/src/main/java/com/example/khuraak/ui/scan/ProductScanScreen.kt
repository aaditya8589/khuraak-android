package com.example.khuraak.ui.scan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.khuraak.Lookup
import com.example.khuraak.domain.Fit
import com.example.khuraak.domain.MealSlot
import com.example.khuraak.domain.Nutrients
import com.example.khuraak.domain.Product
import com.example.khuraak.domain.ProductRules
import com.example.khuraak.domain.Verdict
import com.example.khuraak.ui.components.NumberField
import com.example.khuraak.ui.components.OptionCard
import kotlin.math.roundToInt

@Composable
fun ProductScanScreen(
    slot: MealSlot,
    barcode: String,
    lookup: Lookup,
    verdictFor: (Product, Double) -> Verdict?,
    onRetry: () -> Unit,
    onSaveLabel: (Product) -> Unit,
    onAdd: (product: Product, quantity: Double, unit: String, grams: Double) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    var editing by remember(barcode) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Back") }
        Text("Barcode $barcode", style = MaterialTheme.typography.bodyMedium,
            color = colors.onBackground.copy(alpha = 0.55f))

        when {
            editing || lookup is Lookup.NotFound -> LabelForm(
                barcode = barcode,
                existing = (lookup as? Lookup.Found)?.product,
                intro = if (lookup is Lookup.NotFound)
                    "We don't have this product yet. Photograph the nutrition table and Khuraak will read it, " +
                        "or type the per 100 g values. You'll only need to do this once."
                else "Correct the numbers from the nutrition label (per 100 g column).",
                onSave = { editing = false; onSaveLabel(it) },
                onCancel = if (lookup is Lookup.Found) ({ editing = false }) else null,
            )

            lookup is Lookup.Loading -> Column(Modifier.fillMaxWidth().padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Text("Looking it up…", modifier = Modifier.padding(top = 12.dp), color = colors.onBackground)
            }

            lookup is Lookup.Failed -> {
                Text(lookup.message, style = MaterialTheme.typography.bodyLarge, color = colors.error)
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("Try again") }
                OutlinedButton(onClick = { editing = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Enter from the label")
                }
            }

            lookup is Lookup.Found -> FoundProduct(
                slot = slot, product = lookup.product, verdictFor = verdictFor, onAdd = onAdd,
                onCorrect = { editing = true },
            )
        }
    }
}

@Composable
private fun FoundProduct(
    slot: MealSlot,
    product: Product,
    verdictFor: (Product, Double) -> Verdict?,
    onAdd: (Product, Double, String, Double) -> Unit,
    onCorrect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    data class Option(val label: String, val quantity: Double, val unit: String, val grams: Double)
    val options = buildList {
        product.servingG?.let { add(Option("1 serving · ${it.roundToInt()} g", 1.0, "serving", it)) }
        product.packG?.takeIf { it <= 1000 }?.let {
            add(Option("Whole pack · ${it.roundToInt()} g", 1.0, "pack", it))
            add(Option("Half pack · ${(it / 2).roundToInt()} g", 0.5, "pack", it / 2))
        }
    }
    var picked by remember(product) { mutableStateOf(options.firstOrNull()) }
    var gramsText by remember(product) {
        mutableStateOf((options.firstOrNull()?.grams ?: 100.0).roundToInt().toString())
    }
    val grams = picked?.grams ?: gramsText.toDoubleOrNull() ?: 0.0
    val n = product.per100g * (grams / 100)
    val verdict = if (grams > 0) verdictFor(product, grams) else null

    Text(product.displayName, style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
    Text(
        when (product.source) {
            "openfoodfacts" -> "From Open Food Facts (open, community-run). Check it against the pack."
            "khuraak" -> "Checked by Khuraak."
            else -> "From the label you entered."
        },
        style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.6f),
    )
    Text("Per 100 g: ${product.per100g.kcal.roundToInt()} kcal · ${"%.1f".format(product.per100g.proteinG)} g protein" +
        (product.sugarG?.let { " · ${"%.1f".format(it)} g sugar" } ?: ""),
        style = MaterialTheme.typography.bodyMedium, color = colors.onBackground)

    Text("How much?", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
    options.forEach { o -> OptionCard(o.label, picked == o, { picked = o }) }
    OptionCard("Other amount (grams)", picked == null, { picked = null })
    if (picked == null) {
        NumberField(gramsText, { gramsText = it }, "Amount", "g", decimal = true)
    }

    verdict?.let { v ->
        val tint = when (v.fit) { Fit.FITS -> colors.secondary; Fit.HEAVY -> colors.tertiary; Fit.OVER -> colors.error }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tint.copy(alpha = 0.14f)).padding(16.dp)) {
            Text(v.headline, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text("${n.kcal.roundToInt()} kcal · ${"%.1f".format(n.proteinG)} g protein", style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground)
            Text(v.detail, style = MaterialTheme.typography.bodyMedium, color = colors.onBackground.copy(alpha = 0.8f))
        }
    }

    Button(
        enabled = grams in 1.0..3000.0,
        onClick = {
            val p = picked
            if (p != null) onAdd(product, p.quantity, p.unit, p.grams) else onAdd(product, grams, "g", grams)
        },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp),
    ) { Text("Add to ${slot.label.lowercase()}") }
    TextButton(onClick = onCorrect, modifier = Modifier.fillMaxWidth()) { Text("Numbers look wrong? Enter from label") }
}

@Composable
private fun LabelForm(
    barcode: String,
    existing: Product?,
    intro: String,
    onSave: (Product) -> Unit,
    onCancel: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    fun fmt(d: Double?) = d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) } ?: ""
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var kcal by remember { mutableStateOf(fmt(existing?.per100g?.kcal)) }
    var protein by remember { mutableStateOf(fmt(existing?.per100g?.proteinG)) }
    var carbs by remember { mutableStateOf(fmt(existing?.per100g?.carbsG)) }
    var fat by remember { mutableStateOf(fmt(existing?.per100g?.fatG)) }
    var sugar by remember { mutableStateOf(fmt(existing?.sugarG)) }
    var pack by remember { mutableStateOf(fmt(existing?.packG)) }
    var acceptedWarning by remember { mutableStateOf(false) }
    var readMessage by remember { mutableStateOf<String?>(null) }
    var reading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val photoUri = remember { labelPhotoUri(context) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (!saved) return@rememberLauncherForActivityResult
        reading = true
        readNutritionLabel(context, photoUri, onResult = { r ->
            reading = false
            fun put(v: Double?, set: (String) -> Unit) { v?.let { set(fmt(it)) } }
            put(r.kcal) { kcal = it }; put(r.proteinG) { protein = it }; put(r.carbsG) { carbs = it }
            put(r.fatG) { fat = it }; put(r.sugarG) { sugar = it }; put(r.packG) { pack = it }
            acceptedWarning = false
            readMessage = when {
                r.foundCount == 0 -> "Couldn't read the table. Lay the packet flat in good light, " +
                    "fill the frame with the nutrition table, and try again. Or type the values below."
                r.perServingOnly -> "This label may only show per-serving values. Check that these are per 100 g."
                r.foundCount < 4 -> "Read ${r.foundCount} of 4 main values. Fill in the rest and check them against the pack."
                else -> "Read all values. Please check them against the pack before saving."
            }
        }, onError = { msg -> reading = false; readMessage = msg })
    }

    val n = Nutrients(kcal.toDoubleOrNull() ?: 0.0, protein.toDoubleOrNull() ?: 0.0,
        carbs.toDoubleOrNull() ?: 0.0, fat.toDoubleOrNull() ?: 0.0)
    val complete = name.isNotBlank() && kcal.toDoubleOrNull() != null && protein.toDoubleOrNull() != null &&
        carbs.toDoubleOrNull() != null && fat.toDoubleOrNull() != null
    val warning = if (complete) ProductRules.labelWarning(n) else null

    Text(intro, style = MaterialTheme.typography.bodyLarge, color = colors.onBackground.copy(alpha = 0.8f))
    Button(
        enabled = !reading,
        onClick = { readMessage = null; takePhoto.launch(photoUri) },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp),
    ) { Text(if (reading) "Reading the label…" else "Take a photo of the nutrition table") }
    readMessage?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium,
            color = if (it.startsWith("Read all")) colors.secondary else colors.error)
    }
    OutlinedTextField(name, { name = it.take(80) }, label = { Text("Product name") }, singleLine = true,
        modifier = Modifier.fillMaxWidth())
    OutlinedTextField(brand, { brand = it.take(40) }, label = { Text("Brand (optional)") }, singleLine = true,
        modifier = Modifier.fillMaxWidth())
    Text("Per 100 g", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberField(kcal, { kcal = it; acceptedWarning = false }, "Energy", "kcal", Modifier.weight(1f), decimal = true)
        NumberField(protein, { protein = it; acceptedWarning = false }, "Protein", "g", Modifier.weight(1f), decimal = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberField(carbs, { carbs = it; acceptedWarning = false }, "Carbs", "g", Modifier.weight(1f), decimal = true)
        NumberField(fat, { fat = it; acceptedWarning = false }, "Fat", "g", Modifier.weight(1f), decimal = true)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberField(sugar, { sugar = it }, "Sugar (optional)", "g", Modifier.weight(1f), decimal = true)
        NumberField(pack, { pack = it }, "Pack size (optional)", "g", Modifier.weight(1f), decimal = true)
    }
    Text("If the label only shows kJ, divide by 4.2 to get kcal.", style = MaterialTheme.typography.bodyMedium,
        color = colors.onBackground.copy(alpha = 0.55f))
    if (warning != null) {
        Text(warning, style = MaterialTheme.typography.bodyMedium, color = colors.error)
    }
    Button(
        enabled = complete,
        onClick = {
            if (warning != null && !acceptedWarning) {
                acceptedWarning = true   // second tap saves anyway; labels are sometimes rounded oddly
            } else {
                onSave(Product(barcode, name.trim(), brand.trim().ifBlank { null }, n, sugar.toDoubleOrNull(),
                    existing?.servingG, pack.toDoubleOrNull(), "label"))
            }
        },
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp),
    ) { Text(if (warning != null && acceptedWarning) "Save anyway" else "Save product") }
    onCancel?.let { TextButton(onClick = it, modifier = Modifier.fillMaxWidth()) { Text("Cancel") } }
}
