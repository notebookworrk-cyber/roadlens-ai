package com.roadlens.ai.vision

import android.graphics.Bitmap
import com.roadlens.engine.detection.SegmentedDetection

data class SegmentationFrame(
    val detections: List<SegmentedDetection>,
    val inferenceMs: Long,
)

interface VehicleSegmenter {
    val modelName: String
    val isReady: Boolean
    val status: String
    suspend fun segment(bitmap: Bitmap, confidenceThreshold: Float = 0.25f): SegmentationFrame
    fun close()
}
