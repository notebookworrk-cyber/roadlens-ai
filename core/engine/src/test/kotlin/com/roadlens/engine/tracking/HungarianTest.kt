package com.roadlens.engine.tracking

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HungarianTest {

    @Test
    fun `finds the optimal assignment`() {
        val cost = arrayOf(
            doubleArrayOf(4.0, 1.0, 3.0),
            doubleArrayOf(2.0, 0.0, 5.0),
            doubleArrayOf(3.0, 2.0, 2.0),
        )
        val assignment = Hungarian.assign(cost)
        assertThat(assignment.toList()).isEqualTo(listOf(1, 0, 2))

        val total = assignment.indices.sumOf { cost[it][assignment[it]] }
        assertThat(total).isEqualTo(5.0)
    }

    @Test
    fun `handles an empty matrix`() {
        assertThat(Hungarian.assign(emptyArray())).isEmpty()
    }

    @Test
    fun `matches overlapping boxes and rejects non-overlapping ones`() {
        val tracks = listOf(
            com.roadlens.engine.geometry.Box(0f, 0f, 10f, 10f),
            com.roadlens.engine.geometry.Box(100f, 100f, 110f, 110f),
        )
        val detections = listOf(
            com.roadlens.engine.geometry.Box(1f, 1f, 11f, 11f),
            com.roadlens.engine.geometry.Box(500f, 500f, 510f, 510f),
        )
        val matches = Hungarian.matchByIou(tracks, detections, iouThreshold = 0.3f)
        assertThat(matches).containsExactly(0, 0)
    }
}
