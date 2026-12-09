package ai.roadlens.vision.stubs

import android.graphics.Bitmap
import ai.roadlens.vision.ColourEstimator
import ai.roadlens.vision.ColourResult
import ai.roadlens.vision.Detection
import ai.roadlens.vision.PlateRecognizer
import ai.roadlens.vision.PlateResult
import ai.roadlens.vision.PlateStatus
import ai.roadlens.vision.SegmentedVehicle
import ai.roadlens.vision.TrackedVehicle
import ai.roadlens.vision.Tracker
import ai.roadlens.vision.VehicleDetector
import ai.roadlens.vision.Segmenter

/**
 * Explicit stubs for the vision engine. Each one throws NotImplementedError
 * with the phase that will implement it — so a missing model can never be
 * mistaken for a working detector. Delete a stub only when the real
 * implementation (with its test evidence) replaces it.
 */
object VisionStubs {

    val detector: VehicleDetector = object : VehicleDetector {
        override fun detect(frame: Bitmap): List<Detection> =
            throw NotImplementedError("VehicleDetector: YOLO11n-seg wiring lands in Phase 04 (T04).")
    }

    val segmenter: Segmenter = object : Segmenter {
        override fun segment(frame: Bitmap): List<SegmentedVehicle> =
            throw NotImplementedError("Segmenter: YOLO11n-seg mask assembly lands in Phase 04 (T05).")
    }

    val tracker: Tracker = object : Tracker {
        override fun update(detections: List<Detection>, timestampMillis: Long): List<TrackedVehicle> =
            throw NotImplementedError("Tracker: ByteTrack Kotlin port lands in Phase 05 (T06).")
    }

    val plateRecognizer: PlateRecognizer = object : PlateRecognizer {
        override fun recognize(plateCrop: Bitmap): PlateResult =
            throw NotImplementedError("PlateRecognizer: plate detector + ML Kit OCR land in Phase 06 (T09).")
    }

    val colourEstimator: ColourEstimator = object : ColourEstimator {
        override fun estimate(vehicleCrop: Bitmap, mask: Bitmap?): ColourResult =
            throw NotImplementedError("ColourEstimator: mask sampling + HSV/k-means lands in Phase 07 (T07).")
    }
}

/** Convenience for callers that only need the "not ready" verdict. */
fun plateNotReadable(): PlateResult =
    PlateResult(text = null, confidence = 0f, status = PlateStatus.NOT_READABLE)
