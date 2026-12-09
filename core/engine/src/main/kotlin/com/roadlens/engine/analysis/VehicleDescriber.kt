package com.roadlens.engine.analysis

import com.roadlens.engine.color.ColorEstimate
import com.roadlens.engine.color.VehicleColor
import com.roadlens.engine.detection.VehicleClasses
import com.roadlens.engine.plates.PlateStatus
import com.roadlens.engine.plates.PlateValidation

data class VehicleDescription(
    val trackId: Int,
    val category: String,
    val mainColor: String,
    val secondaryColor: String?,
    val bodyStyle: String,
    val appearance: String,
    val possibleMake: String,
    val confidenceLabel: String,
)

/**
 * Produces structured, evidence-limited descriptions. Body style is a
 * documented heuristic from class and box aspect ratio; make/model is not
 * claimed without a dedicated recognition model.
 */
object VehicleDescriber {

    fun describe(
        trackId: Int,
        className: String,
        boxAspectRatio: Float,
        color: ColorEstimate?,
        plate: PlateValidation?,
    ): VehicleDescription {
        val bodyStyle = bodyStyle(className, boxAspectRatio)
        val mainColor = color?.dominant?.label ?: VehicleColor.UNKNOWN.label
        val secondary = color?.secondary?.label

        val colorPhrase = when {
            color == null || color.dominant == VehicleColor.UNKNOWN -> "body colour could not be estimated"
            color.metallic -> "a metallic-appearing $mainColor body"
            color.secondary != null -> "a $mainColor body with $secondary accents"
            else -> "a $mainColor body"
        }

        val platePhrase = when {
            plate == null -> "no registration plate was read"
            plate.status == PlateStatus.INVALID -> "the visible plate did not match a supported format"
            plate.status == PlateStatus.UNVERIFIED -> "plate text '${plate.normalized}' is formatted as unverified"
            else -> "plate '${plate.normalized}' passed format validation"
        }

        val appearance = buildString {
            append(className)
            append(" with ")
            append(colorPhrase)
            append("; ")
            append(platePhrase)
            append(". Glass and wheels are excluded from colour sampling where the mask allows.")
        }

        val confidenceLabel = when {
            color == null || color.dominant == VehicleColor.UNKNOWN -> "Low"
            color.confidence >= 0.75f -> "Moderate"
            else -> "Low-Moderate"
        }

        return VehicleDescription(
            trackId = trackId,
            category = className,
            mainColor = mainColor,
            secondaryColor = secondary,
            bodyStyle = bodyStyle,
            appearance = appearance,
            possibleMake = "Unknown",
            confidenceLabel = confidenceLabel,
        )
    }

    private fun bodyStyle(className: String, aspectRatio: Float): String = when (className) {
        VehicleClasses.CAR -> when {
            aspectRatio >= 1.9f -> "Sedan / long profile (heuristic, uncertain)"
            aspectRatio >= 1.25f -> "Hatchback / compact profile (heuristic, uncertain)"
            else -> "Car (style uncertain)"
        }
        VehicleClasses.MOTORCYCLE -> "Motorcycle"
        VehicleClasses.SCOOTER -> "Scooter"
        VehicleClasses.BUS -> "Bus"
        VehicleClasses.TRUCK -> "Truck"
        VehicleClasses.VAN -> "Van"
        VehicleClasses.AUTO_RICKSHAW -> "Auto-rickshaw (three-wheeler)"
        else -> "Unknown"
    }
}
