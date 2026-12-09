package com.roadlens.ai.vision

import android.graphics.Bitmap
import com.roadlens.engine.plates.IndianPlateValidator
import com.roadlens.engine.plates.PlateStatus
import com.roadlens.engine.plates.PlateValidation

data class PlateReading(
    val validation: PlateValidation,
    val ocrConfidence: Float?,
    val ocrEngine: String,
    val candidatesTried: Int,
)

/**
 * Local plate pipeline: propose plate-like regions with classical CV, run
 * on-device OCR, then validate the extracted text against Indian formats.
 * Missing characters are never filled in.
 */
class PlateIntelligence(private val ocr: OcrEngine) {

    private val plateLike = Regex("[A-Z]{2}[\\s.-]?\\d{1,2}[\\s.-]?[A-Z]{1,3}[\\s.-]?\\d{4}")
    private val bharatLike = Regex("\\d{2}[\\s.-]?BH[\\s.-]?\\d{4}[\\s.-]?[A-Z]{1,2}")

    suspend fun analyze(vehicleCrop: Bitmap): PlateReading? {
        if (vehicleCrop.width < 24 || vehicleCrop.height < 12) return null

        val candidates = buildList {
            addAll(OpenCvPlateLocator.locate(vehicleCrop))
            // The full crop is a legitimate fallback candidate; validation filters noise.
            add(vehicleCrop)
        }

        var best: PlateReading? = null
        var tried = 0
        for (candidate in candidates) {
            tried++
            val result = ocr.recognize(candidate)
            for (text in tokens(result)) {
                val validation = IndianPlateValidator.validate(text)
                if (validation.status == PlateStatus.INVALID) continue
                if (best == null || validation.formatConfidence > best!!.validation.formatConfidence) {
                    best = PlateReading(validation, result.confidence, ocr.name, tried)
                }
            }
            if (best?.validation?.status == PlateStatus.HIGH_CONFIDENCE) break
        }
        return best
    }

    private fun tokens(result: OcrResult): List<String> {
        val raw = buildList {
            addAll(result.lines)
            add(result.text)
        }
        val upper = raw.joinToString(" ").uppercase()
        val extracted = buildList {
            plateLike.findAll(upper).forEach { add(it.value) }
            bharatLike.findAll(upper).forEach { add(it.value) }
        }
        return (raw + extracted).filter { it.isNotBlank() }
    }
}
