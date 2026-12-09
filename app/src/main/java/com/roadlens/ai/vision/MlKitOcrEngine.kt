package com.roadlens.ai.vision

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * On-device ML Kit text recognition. Processing happens locally; no image is
 * uploaded. ML Kit does not expose per-line confidence, so [OcrResult.confidence]
 * is null rather than a made-up number.
 */
class MlKitOcrEngine : OcrEngine {
    override val name: String = "ML Kit on-device text recognition (Latin)"

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    override suspend fun recognize(bitmap: Bitmap): OcrResult = suspendCancellableCoroutine { continuation ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { text ->
                val lines = text.textBlocks.flatMap { block -> block.lines.map { it.text } }
                if (continuation.isActive) {
                    continuation.resume(OcrResult(text = text.text, lines = lines, confidence = null))
                }
            }
            .addOnFailureListener {
                if (continuation.isActive) {
                    continuation.resume(OcrResult(text = "", lines = emptyList(), confidence = null))
                }
            }
    }

    override fun close() {
        recognizer.close()
    }
}
