package com.example.khuraak.ui.scan

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.khuraak.domain.LabelParser
import com.example.khuraak.domain.LabelReading
import com.example.khuraak.domain.OcrLine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.IOException

/** Where the camera app saves the label photo (private cache; deleted after reading). */
fun labelPhotoUri(context: Context): Uri {
    val dir = File(context.cacheDir, "labels").apply { mkdirs() }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(dir, "label.jpg"))
}

/** Reads the nutrition table from the photo on the phone (no upload). */
fun readNutritionLabel(
    context: Context,
    uri: Uri,
    onResult: (LabelReading) -> Unit,
    onError: (String) -> Unit,
) {
    val image = try {
        InputImage.fromFilePath(context, uri)
    } catch (e: IOException) {
        onError("Couldn't open the photo. Please try again.")
        return
    }
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
        .addOnSuccessListener { text ->
            val lines = text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                line.boundingBox?.let { b -> OcrLine(line.text, b.left, b.top, b.right, b.bottom) }
            }
            File(context.cacheDir, "labels/label.jpg").delete()
            onResult(LabelParser.parse(lines))
        }
        .addOnFailureListener {
            onError("Text reading isn't ready yet on this phone. Check your internet once, then try again.")
        }
}
