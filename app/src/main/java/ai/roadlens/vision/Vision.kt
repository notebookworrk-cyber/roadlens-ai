package ai.roadlens.vision

import android.graphics.Bitmap

/**
 * Vision-engine contracts (Phase 03: interfaces only).
 *
 * NOT IMPLEMENTED — every function has a stub in vision/stubs that throws
 * NotImplementedError until its phase lands. Nothing here fakes a detection,
 * a mask, a plate or a colour. See docs/TECHNICAL_DECISIONS.md (D3–D7).
 */

data class BoundingBox(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class Detection(
    val label: String,
    val confidence: Float,
    val box: BoundingBox
)

data class SegmentedVehicle(
    val detection: Detection,
    /** Per-instance mask bitmap (white = vehicle pixels). Same size as the input frame. */
    val mask: Bitmap
)

data class TrackedVehicle(
    val trackId: Int,
    val detection: Detection,
    val mask: Bitmap?,
    val firstSeenMillis: Long,
    val lastSeenMillis: Long
)

enum class PlateStatus { HIGH_CONFIDENCE, UNVERIFIED, NOT_READABLE }

data class PlateResult(
    /** Normalised plate text (spaces stripped), or null if nothing readable. */
    val text: String?,
    val confidence: Float,
    val status: PlateStatus
)

data class ColourResult(
    val name: String,
    val confidence: Float,
    /** Second-closest colour when the vote is close (e.g. silver vs white). */
    val runnerUp: String?
)

/** D3 — YOLO11n-seg via LiteRT. Phase 04. */
interface VehicleDetector {
    fun detect(frame: Bitmap): List<Detection>
}

/** D3 — instance segmentation (per-vehicle pixel masks). Phase 04. */
interface Segmenter {
    fun segment(frame: Bitmap): List<SegmentedVehicle>
}

/** D4 — ByteTrack port (tracking-by-detection, IoU + Kalman). Phase 05. */
interface Tracker {
    fun update(detections: List<Detection>, timestampMillis: Long): List<TrackedVehicle>
}

/** D5 + D6 — plate detector + ML Kit OCR + regex validation. Phase 06. */
interface PlateRecognizer {
    fun recognize(plateCrop: Bitmap): PlateResult
}

/** D7 — mask sampling + HSV/k-means colour estimation. Phase 07. */
interface ColourEstimator {
    fun estimate(vehicleCrop: Bitmap, mask: Bitmap?): ColourResult
}
