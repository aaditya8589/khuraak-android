package com.example.khuraak.ui.scan

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Opens Google's code scanner (runs in Google Play services, so the app needs
 * no camera permission). Only retail product barcodes are accepted.
 */
fun scanProductBarcode(
    context: Context,
    onBarcode: (String) -> Unit,
    onError: (String) -> Unit,
) {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
        .enableAutoZoom()
        .build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { barcode ->
            val code = barcode.rawValue?.filter { it.isDigit() }
            if (code.isNullOrEmpty()) onError("Couldn't read that barcode. Try again.") else onBarcode(code)
        }
        .addOnFailureListener { e ->
            onError(e.message ?: "The scanner isn't available on this phone right now.")
        }
    // Cancelling (back button) needs no handling: the user stays on the Add food screen.
}
