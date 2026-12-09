package com.roadlens.engine.tracking

import com.google.common.truth.Truth.assertThat
import com.roadlens.engine.detection.Detection
import com.roadlens.engine.geometry.Box
import org.junit.Test

class ByteTrackerTest {

    private fun detection(x: Float, y: Float, confidence: Float = 0.9f): Detection =
        Detection(
            box = Box(x, y, x + 40f, y + 40f),
            classId = 2,
            className = "Car",
            confidence = confidence,
        )

    @Test
    fun `keeps ids stable across frames`() {
        val tracker = ByteTracker()
        tracker.update(listOf(detection(0f, 0f), detection(200f, 0f)))

        var ids = emptySet<Int>()
        for (frame in 1..8) {
            val result = tracker.update(listOf(detection(frame * 2f, 0f), detection(200f + frame * 2f, 0f)))
            ids = result.map { it.trackId }.toSet()
        }
        assertThat(ids).hasSize(2)
    }

    @Test
    fun `retains id through a short occlusion`() {
        val tracker = ByteTracker(TrackerConfig(maxTimeLost = 10))
        tracker.update(listOf(detection(0f, 0f), detection(200f, 0f)))
        // Let both tracks confirm and establish velocity.
        for (frame in 1..3) {
            tracker.update(listOf(detection(frame * 4f, 0f), detection(200f + frame * 4f, 0f)))
        }
        val firstIds = tracker.update(listOf(detection(16f, 0f), detection(216f, 0f))).map { it.trackId }.toSet()
        assertThat(firstIds).hasSize(2)

        // Vehicle A disappears for three frames while B keeps moving.
        for (frame in 5..7) {
            tracker.update(listOf(detection(200f + frame * 4f, 0f)))
        }
        // A reappears near its predicted position.
        val result = tracker.update(listOf(detection(26f, 0f), detection(232f, 0f)))
        assertThat(result.map { it.trackId }).containsAtLeastElementsIn(firstIds)
    }

    @Test
    fun `new vehicle gets a new id`() {
        val tracker = ByteTracker()
        tracker.update(listOf(detection(0f, 0f)))
        val first = tracker.update(listOf(detection(2f, 0f))).single().trackId

        tracker.update(listOf(detection(4f, 0f), detection(400f, 400f)))
        val second = tracker.update(listOf(detection(6f, 0f), detection(402f, 402f)))
            .first { it.box.left > 300f }.trackId

        assertThat(second).isNotEqualTo(first)
    }

    @Test
    fun `drops tracks after the lost limit`() {
        val tracker = ByteTracker(TrackerConfig(maxTimeLost = 2))
        tracker.update(listOf(detection(0f, 0f)))
        tracker.update(listOf(detection(1f, 0f)))
        repeat(6) { tracker.update(emptyList()) }
        assertThat(tracker.activeTrackCount()).isEqualTo(0)
    }
}
