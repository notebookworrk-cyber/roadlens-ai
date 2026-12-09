package com.roadlens.ai.vision

import android.graphics.Bitmap

data class OcrResult(
    val text: String,
    val lines: List<String>,
    /** Null when the OCR engine does not expose a confidence value. */
    val confidence: Float?,
) {
    val hasText: Boolean get() = text.isNotBlank()
}

interface OcrEngine {
    val name: String
    suspend fun recognize(bitmap: Bitmap): OcrResult
    fun close()
}
