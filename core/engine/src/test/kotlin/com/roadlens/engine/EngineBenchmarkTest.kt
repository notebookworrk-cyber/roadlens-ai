package com.roadlens.ai.engine

import com.roadlens.engine.color.VehicleColorAnalyzer
import com.roadlens.engine.detection.Detection
import com.roadlens.engine.geometry.Box
import com.roadlens.engine.mask.Mask
import com.roadlens.engine.tracking.ByteTracker
import com.roadlens.engine.tracking.Hungarian
import java.util.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reports engine throughput on the development machine. These are JVM
 * measurements, not Android device measurements, and are recorded with that
 * caveat in docs/PERFORMANCE_REPORT.md.
 */
class EngineBenchmarkTest {

    private fun now(): Long = System.nanoTime()

    private fun msPerIteration(startNanos: Long, iterations: Int): Double =
        (System.nanoTime() - startNanos) / 1_000_000.0 / iterations

    @Test
    fun `report engine throughput`() {
        val width = 640
        val height = 480
        val pixels = IntArray(width * height) { index ->
            val x = index % width
            val y = index / width
            val r = (x * 255 / width)
            val g = (y * 255 / height)
            val b = 140
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val mask = Mask(
            width,
            height,
            FloatArray(width * height) { index -> if (index % 9 == 0) 0f else 1f },
        )
        val colorAnalyzer = VehicleColorAnalyzer(maxSamples = 20_000)
        repeat(3) { colorAnalyzer.analyze(pixels, width, height, mask) }
        val colorStart = now()
        val colorIterations = 10
        repeat(colorIterations) { colorAnalyzer.analyze(pixels, width, height, mask) }
        val colorMs = msPerIteration(colorStart, colorIterations)

        val tracker = ByteTracker()
        val vehicles = 20
        repeat(5) { frame ->
            tracker.update((0 until vehicles).map { i ->
                Detection(Box(i * 30f + frame * 2f, 10f, i * 30f + 40f + frame * 2f, 60f), 2, "Car", 0.9f)
            })
        }
        val trackerStart = now()
        val trackerFrames = 60
        for (frame in 0 until trackerFrames) {
            tracker.update((0 until vehicles).map { i ->
                Detection(Box(i * 30f + frame * 2f, 10f, i * 30f + 40f + frame * 2f, 60f), 2, "Car", 0.9f)
            })
        }
        val trackerMs = msPerIteration(trackerStart, trackerFrames)

        val random = Random(42)
        val cost = Array(50) { DoubleArray(50) { random.nextDouble() } }
        repeat(3) { Hungarian.assign(Array(50) { r -> cost[r].copyOf() }) }
        val hungarianStart = now()
        val hungarianIterations = 20
        repeat(hungarianIterations) { Hungarian.assign(Array(50) { r -> cost[r].copyOf() }) }
        val hungarianMs = msPerIteration(hungarianStart, hungarianIterations)

        println(
            "BENCHMARK colour_640x480_ms=${"%.2f".format(colorMs)} " +
                "tracker_20vehicles_ms_per_frame=${"%.3f".format(trackerMs)} " +
                "hungarian_50x50_ms=${"%.3f".format(hungarianMs)}",
        )

        assertTrue(colorMs > 0.0)
        assertTrue(trackerMs > 0.0)
        assertTrue(hungarianMs > 0.0)
    }
}
