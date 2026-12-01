package com.quotexsmarttradeai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

class ChartTextRecognizer {

    private val recognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    fun recognize(
        bitmap: Bitmap,
        onSuccess: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {

        if (bitmap.isRecycled) {
            onError(
                IllegalArgumentException("Bitmap is no longer available")
            )
            return
        }

        val image = InputImage.fromBitmap(bitmap, 0)

        recognizer.process(image)
            .addOnSuccessListener { result ->

                val recognizedText = result.text

                onSuccess(recognizedText)
            }
            .addOnFailureListener { exception ->

                onError(exception)
            }
    }

    fun close() {
        recognizer.close()
    }
}

