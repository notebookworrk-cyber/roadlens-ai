package com.roadlens.engine.inference

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class YoloSegPostProcessorTest {

    private val inputSize = 640
    private val numClasses = 80
    private val maskDimensions = 32
    private val protoSize = 160
    private val anchors = 2

    private fun config() = YoloSegConfig(
        inputSize = inputSize,
        numClasses = numClasses,
        maskDimensions = maskDimensions,
        protoHeight = protoSize,
        protoWidth = protoSize,
        confidenceThreshold = 0.25f,
    )

    @Test
    fun `parses a detection and builds a cropped mask`() {
        val channels = 4 + numClasses + maskDimensions
        val predictions = FloatArray(channels * anchors)

        fun set(channel: Int, anchor: Int, value: Float) {
            predictions[channel * anchors + anchor] = value
        }
        set(0, 0, 320f) // cx
        set(1, 0, 320f) // cy
        set(2, 0, 100f) // w
        set(3, 0, 100f) // h
        set(4 + 2, 0, 0.9f) // car score
        set(4 + numClasses, 0, 1.0f) // mask coefficient 0

        // Low-confidence anchor must be filtered out.
        set(0, 1, 320f)
        set(1, 1, 320f)
        set(2, 1, 80f)
        set(3, 1, 80f)
        set(4 + 2, 1, 0.05f)

        val protos = FloatArray(maskDimensions * protoSize * protoSize)
        for (i in 0 until protoSize * protoSize) protos[i] = 1.0f // channel 0 only

        val result = YoloSegPostProcessor.process(
            predictions = predictions,
            protos = protos,
            anchors = anchors,
            config = config(),
            imageWidth = 640,
            imageHeight = 640,
        )

        assertThat(result).hasSize(1)
        val detection = result.first()
        assertThat(detection.detection.className).isEqualTo("Car")
        assertThat(detection.detection.confidence).isWithin(0.001f).of(0.9f)
        assertThat(detection.detection.box.left).isWithin(0.01f).of(270f)
        assertThat(detection.mask.width).isEqualTo(25)
        assertThat(detection.mask.height).isEqualTo(25)
        assertThat(detection.mask.area()).isEqualTo(25 * 25)
        assertThat(detection.maskBox).isEqualTo(detection.detection.box)
    }

    @Test
    fun `undoes letterbox padding for non-square images`() {
        val channels = 4 + numClasses + maskDimensions
        val predictions = FloatArray(channels * anchors)
        fun set(channel: Int, anchor: Int, value: Float) {
            predictions[channel * anchors + anchor] = value
        }
        // Image 1280x640 letterboxes to 640x320 with 160px vertical padding.
        set(0, 0, 320f)
        set(1, 0, 320f)
        set(2, 0, 100f)
        set(3, 0, 100f)
        set(4 + 2, 0, 0.8f)
        set(4 + numClasses, 0, 1.0f)

        val protos = FloatArray(maskDimensions * protoSize * protoSize) { 1.0f }

        val result = YoloSegPostProcessor.process(
            predictions = predictions,
            protos = protos,
            anchors = anchors,
            config = config(),
            imageWidth = 1280,
            imageHeight = 640,
        )

        assertThat(result).hasSize(1)
        val box = result.first().detection.box
        // Model box (270..370, 270..370) maps back to x 540..740, y 220..420.
        assertThat(box.left).isWithin(1f).of(540f)
        assertThat(box.right).isWithin(1f).of(740f)
        assertThat(box.top).isWithin(1f).of(220f)
        assertThat(box.bottom).isWithin(1f).of(420f)
    }
}
