package com.roadlens.ai.vision

import android.graphics.Bitmap
import android.os.SystemClock
import com.roadlens.engine.analysis.VehicleDescription
import com.roadlens.engine.analysis.VehicleDescriber
import com.roadlens.engine.color.ColorEstimate
import com.roadlens.engine.color.VehicleColorAnalyzer
import com.roadlens.engine.geometry.Box
import com.roadlens.engine.plates.PlateStatus
import com.roadlens.engine.tracking.ByteTracker

data class TrackSummary(
    val trackId: Int,
    val className: String,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val framesSeen: Int,
    val bestBox: Box,
    val confidence: Float,
    val color: ColorEstimate?,
    val plate: PlateReading?,
    val description: VehicleDescription?,
)

/**
 * Orchestrates the per-frame pipeline: segmentation -> tracking -> mask-gated
 * colour estimation -> throttled plate OCR -> structured description.
 *
 * It performs real inference through [VehicleSegmenter]; when no model is
 * installed the pipeline returns an empty analysis rather than placeholder
 * boxes.
 */
class TrafficAnalyzer(
    private val segmenter: VehicleSegmenter,
    private val plateIntelligence: PlateIntelligence,
    private val tracker: ByteTracker = ByteTracker(),
    private val colorAnalyzer: VehicleColorAnalyzer = VehicleColorAnalyzer(),
) {
    private data class Accumulator(
        val trackId: Int,
        var className: String,
        var firstSeenMs: Long,
        var lastSeenMs: Long,
        var framesSeen: Int = 0,
        var bestBox: Box,
        var confidence: Float,
        var color: ColorEstimate? = null,
        var plate: PlateReading? = null,
        var description: VehicleDescription? = null,
        var ocrAttempts: Int = 0,
    )

    private val accumulators = LinkedHashMap<Int, Accumulator>()

    val isModelReady: Boolean get() = segmenter.isReady
    val modelStatus: String get() = segmenter.status

    suspend fun analyze(
        bitmap: Bitmap,
        frameIndex: Long,
        timestampMs: Long,
        confidenceThreshold: Float,
    ): FrameAnalysis {
        val start = SystemClock.elapsedRealtime()
        val segmentation = segmenter.segment(bitmap, confidenceThreshold)
        val detections = segmentation.detections.map {
            it.detection.copy(frameIndex = frameIndex, timestampMs = timestampMs)
        }
        val tracked = tracker.update(detections)

        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        val analyzed = tracked.map { vehicle ->
            val accumulator = accumulators.getOrPut(vehicle.trackId) {
                Accumulator(
                    trackId = vehicle.trackId,
                    className = vehicle.className,
                    firstSeenMs = timestampMs,
                    lastSeenMs = timestampMs,
                    bestBox = vehicle.box,
                    confidence = vehicle.confidence,
                )
            }
            accumulator.className = vehicle.className
            accumulator.lastSeenMs = timestampMs
            accumulator.framesSeen++
            accumulator.bestBox = vehicle.box
            accumulator.confidence = maxOf(accumulator.confidence, vehicle.confidence)

            val detection = segmentation.detections.maxByOrNull { it.detection.box.iou(vehicle.box) }
                ?.takeIf { it.detection.box.iou(vehicle.box) > 0.1f }

            if (detection != null) {
                val samples = MaskSampling.collect(
                    pixels = pixels,
                    width = bitmap.width,
                    height = bitmap.height,
                    mask = detection.mask,
                    maskBox = detection.maskBox,
                )
                val color = colorAnalyzer.analyzePixels(samples)
                if (color.dominant != com.roadlens.engine.color.VehicleColor.UNKNOWN) {
                    if (accumulator.color == null || color.confidence > accumulator.color!!.confidence) {
                        accumulator.color = color
                    }
                }
            }

            val needsPlate = accumulator.plate == null ||
                accumulator.plate!!.validation.status != PlateStatus.HIGH_CONFIDENCE
            if (needsPlate && accumulator.ocrAttempts < 3 && accumulator.framesSeen % 10 == 1) {
                accumulator.ocrAttempts++
                val crop = cropVehicle(bitmap, vehicle.box)
                if (crop != null) {
                    val reading = plateIntelligence.analyze(crop)
                    crop.recycle()
                    if (reading != null && (accumulator.plate == null ||
                            reading.validation.formatConfidence > accumulator.plate!!.validation.formatConfidence)
                    ) {
                        accumulator.plate = reading
                    }
                }
            }

            val description = VehicleDescriber.describe(
                trackId = vehicle.trackId,
                className = vehicle.className,
                boxAspectRatio = vehicle.box.aspectRatio,
                color = accumulator.color,
                plate = accumulator.plate?.validation,
            )
            accumulator.description = description

            AnalyzedVehicle(
                tracked = vehicle,
                color = accumulator.color,
                plate = accumulator.plate,
                description = description,
            )
        }

        return FrameAnalysis(
            frameIndex = frameIndex,
            timestampMs = timestampMs,
            inferenceMs = SystemClock.elapsedRealtime() - start,
            detections = segmentation.detections,
            vehicles = analyzed,
        )
    }

    fun summaries(): List<TrackSummary> = accumulators.values.map { acc ->
        TrackSummary(
            trackId = acc.trackId,
            className = acc.className,
            firstSeenMs = acc.firstSeenMs,
            lastSeenMs = acc.lastSeenMs,
            framesSeen = acc.framesSeen,
            bestBox = acc.bestBox,
            confidence = acc.confidence,
            color = acc.color,
            plate = acc.plate,
            description = acc.description,
        )
    }

    fun reset() {
        tracker.reset()
        accumulators.clear()
    }

    private fun cropVehicle(bitmap: Bitmap, box: Box): Bitmap? {
        val left = box.left.toInt().coerceIn(0, bitmap.width - 1)
        val top = box.top.toInt().coerceIn(0, bitmap.height - 1)
        val right = box.right.toInt().coerceIn(left + 1, bitmap.width)
        val bottom = box.bottom.toInt().coerceIn(top + 1, bitmap.height)
        if (right - left < 16 || bottom - top < 16) return null
        return runCatching { Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top) }.getOrNull()
    }
}
