package com.example.khuraak.ui.cart

import android.content.Context
import android.net.Uri
import com.example.khuraak.domain.OcrLine
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.IOException

/** Reads the text of a cart screenshot on the phone (nothing is uploaded). */
fun readCartScreenshot(context: Context, uri: Uri, onLines: (List<OcrLine>) -> Unit, onError: (String) -> Unit) {
    val image = try {
        InputImage.fromFilePath(context, uri)
    } catch (e: IOException) {
        onError("Couldn't open that image. Please try again.")
        return
    }
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(image)
        .addOnSuccessListener { text ->
            onLines(text.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                line.boundingBox?.let { b -> OcrLine(line.text, b.left, b.top, b.right, b.bottom) }
            })
        }
        .addOnFailureListener {
            onError("Text reading isn't ready yet on this phone. Check your internet once, then try again.")
        }
}
