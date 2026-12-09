package com.roadlens.engine.detection

import com.roadlens.engine.geometry.Box
import com.roadlens.engine.mask.Mask

/** A single object detection in one frame. */
data class Detection(
    val box: Box,
    val classId: Int,
    val className: String,
    val confidence: Float,
    val frameIndex: Long = 0,
    val timestampMs: Long = 0,
)

/** A detection with its per-instance segmentation mask. */
data class SegmentedDetection(
    val detection: Detection,
    val mask: Mask,
    /** Region of the source image that [mask] maps onto. */
    val maskBox: Box = detection.box,
)

/**
 * COCO class ids that are road vehicles, plus the display names used by
 * RoadLens. Custom models may use different ids, so the mapping is explicit
 * and configurable at the model descriptor level.
 */
object VehicleClasses {
    const val CAR = "Car"
    const val MOTORCYCLE = "Motorcycle"
    const val SCOOTER = "Scooter"
    const val BUS = "Bus"
    const val TRUCK = "Truck"
    const val VAN = "Van"
    const val AUTO_RICKSHAW = "Auto-rickshaw"
    const val OTHER = "Other vehicle"

    /** COCO ids: bicycle 1, car 2, motorcycle 3, bus 5, truck 7. */
    private val cocoVehicleIds = setOf(2, 3, 5, 7)

    fun isCocoVehicle(classId: Int): Boolean = classId in cocoVehicleIds

    fun cocoDisplayName(classId: Int): String? = when (classId) {
        2 -> CAR
        3 -> MOTORCYCLE
        5 -> BUS
        7 -> TRUCK
        else -> null
    }
}
