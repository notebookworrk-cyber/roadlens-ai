package com.roadlens.ai.vision

import com.roadlens.engine.analysis.VehicleDescription
import com.roadlens.engine.color.ColorEstimate
import com.roadlens.engine.detection.SegmentedDetection
import com.roadlens.engine.tracking.TrackedVehicle

data class AnalyzedVehicle(
    val tracked: TrackedVehicle,
    val color: ColorEstimate? = null,
    val plate: PlateReading? = null,
    val description: VehicleDescription? = null,
)

data class FrameAnalysis(
    val frameIndex: Long,
    val timestampMs: Long,
    val inferenceMs: Long,
    val detections: List<SegmentedDetection> = emptyList(),
    val vehicles: List<AnalyzedVehicle> = emptyList(),
)
