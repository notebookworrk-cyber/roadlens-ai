package com.roadlens.engine.color

import com.google.common.truth.Truth.assertThat
import com.roadlens.engine.mask.Mask
import org.junit.Test

class VehicleColorAnalyzerTest {

    private val width = 40
    private val height = 40

    private fun maskRect(left: Int, top: Int, right: Int, bottom: Int): Mask {
        val data = FloatArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in left until right && y in top until bottom) 1f else 0f
        }
        return Mask(width, height, data)
    }

    private fun argb(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `blue body wins over a dark window patch`() {
        val windowLeft = 12
        val windowTop = 12
        val windowRight = 28
        val windowBottom = 18
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            if (x in windowLeft until windowRight && y in windowTop until windowBottom) {
                argb(15, 15, 15)
            } else {
                argb(30, 60, 180)
            }
        }
        val estimate = VehicleColorAnalyzer().analyze(pixels, width, height, maskRect(8, 8, 32, 32))
        assertThat(estimate.dominant).isEqualTo(VehicleColor.BLUE)
        assertThat(estimate.confidence).isGreaterThan(0.5f)
    }

    @Test
    fun `white body is classified as white`() {
        val pixels = IntArray(width * height) { argb(235, 235, 235) }
        val estimate = VehicleColorAnalyzer().analyze(pixels, width, height, maskRect(8, 8, 32, 32))
        assertThat(estimate.dominant).isEqualTo(VehicleColor.WHITE)
    }

    @Test
    fun `black body is not rejected as an outlier`() {
        val pixels = IntArray(width * height) { argb(18, 18, 18) }
        val estimate = VehicleColorAnalyzer().analyze(pixels, width, height, maskRect(8, 8, 32, 32))
        assertThat(estimate.dominant).isEqualTo(VehicleColor.BLACK)
    }

    @Test
    fun `red body survives shadow contamination`() {
        val pixels = IntArray(width * height) { index ->
            val y = index / width
            if (y in 28..31) argb(25, 25, 25) else argb(180, 30, 30)
        }
        val estimate = VehicleColorAnalyzer().analyze(pixels, width, height, maskRect(8, 8, 32, 32))
        assertThat(estimate.dominant).isEqualTo(VehicleColor.RED)
    }

    @Test
    fun `empty mask yields unknown with zero confidence`() {
        val pixels = IntArray(width * height) { argb(200, 200, 200) }
        val estimate = VehicleColorAnalyzer().analyze(pixels, width, height, maskRect(0, 0, 0, 0))
        assertThat(estimate.dominant).isEqualTo(VehicleColor.UNKNOWN)
        assertThat(estimate.confidence).isEqualTo(0f)
    }
}
