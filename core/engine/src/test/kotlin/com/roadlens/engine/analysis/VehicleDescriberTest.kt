package com.roadlens.engine.analysis

import com.google.common.truth.Truth.assertThat
import com.roadlens.engine.color.ColorEstimate
import com.roadlens.engine.color.VehicleColor
import com.roadlens.engine.plates.IndianPlateValidator
import org.junit.Test

class VehicleDescriberTest {

    @Test
    fun `never claims a make or model without evidence`() {
        val description = VehicleDescriber.describe(
            trackId = 14,
            className = "Car",
            boxAspectRatio = 1.7f,
            color = ColorEstimate(VehicleColor.SILVER, null, 0.8f, 0.82f, true, 5000),
            plate = IndianPlateValidator.validate("KA 05 MJ 1234"),
        )
        assertThat(description.possibleMake).isEqualTo("Unknown")
        assertThat(description.mainColor).isEqualTo("Metallic Silver")
        assertThat(description.appearance).contains("KA05MJ1234")
    }

    @Test
    fun `invalid plate is reported as unreadable not guessed`() {
        val description = VehicleDescriber.describe(
            trackId = 2,
            className = "Truck",
            boxAspectRatio = 2.5f,
            color = null,
            plate = IndianPlateValidator.validate("XX 9"),
        )
        assertThat(description.appearance).doesNotContain("XX9")
        assertThat(description.confidenceLabel).isEqualTo("Low")
    }
}
