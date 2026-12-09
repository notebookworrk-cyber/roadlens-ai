package com.roadlens.engine.tracking

import kotlin.math.abs

/**
 * O(n^3) Hungarian (Kuhn-Munkres) assignment for rectangular cost matrices,
 * minimising total cost. Rows must be <= columns; the caller pads otherwise.
 * Returns the column assigned to each row, or -1 when unassigned.
 */
object Hungarian {

    fun assign(cost: Array<DoubleArray>): IntArray {
        if (cost.isEmpty()) return IntArray(0)
        val n = cost.size
        val m = cost[0].size
        require(n <= m) { "Hungarian requires rows <= columns (pad the matrix)" }
        require(cost.all { it.size == m }) { "Cost matrix must be rectangular" }

        val u = DoubleArray(n + 1)
        val v = DoubleArray(m + 1)
        val p = IntArray(m + 1)
        val way = IntArray(m + 1)

        for (i in 1..n) {
            p[0] = i
            var j0 = 0
            val minv = DoubleArray(m + 1) { Double.POSITIVE_INFINITY }
            val used = BooleanArray(m + 1)
            do {
                used[j0] = true
                val i0 = p[j0]
                var delta = Double.POSITIVE_INFINITY
                var j1 = 0
                for (j in 1..m) {
                    if (!used[j]) {
                        val cur = cost[i0 - 1][j - 1] - u[i0] - v[j]
                        if (cur < minv[j]) {
                            minv[j] = cur
                            way[j] = j0
                        }
                        if (minv[j] < delta) {
                            delta = minv[j]
                            j1 = j
                        }
                    }
                }
                for (j in 0..m) {
                    if (used[j]) {
                        u[p[j]] += delta
                        v[j] -= delta
                    } else {
                        minv[j] -= delta
                    }
                }
                j0 = j1
            } while (p[j0] != 0)

            do {
                val j1 = way[j0]
                p[j0] = p[j1]
                j0 = j1
            } while (j0 != 0)
        }

        val result = IntArray(n) { -1 }
        for (j in 1..m) {
            if (p[j] != 0) result[p[j] - 1] = j - 1
        }
        return result
    }

    /**
     * Matches detections to tracks by maximising IoU, rejecting pairs whose
     * IoU is below [iouThreshold]. Returns trackIndex -> detectionIndex.
     */
    fun matchByIou(
        trackBoxes: List<com.roadlens.engine.geometry.Box>,
        detectionBoxes: List<com.roadlens.engine.geometry.Box>,
        iouThreshold: Float,
    ): Map<Int, Int> {
        if (trackBoxes.isEmpty() || detectionBoxes.isEmpty()) return emptyMap()
        val n = maxOf(trackBoxes.size, detectionBoxes.size)
        val cost = Array(n) { DoubleArray(n) { 1.0 } }
        for (t in trackBoxes.indices) {
            for (d in detectionBoxes.indices) {
                val iou = trackBoxes[t].iou(detectionBoxes[d])
                cost[t][d] = 1.0 - iou
            }
        }
        val assignment = assign(cost)
        val matches = mutableMapOf<Int, Int>()
        for (t in trackBoxes.indices) {
            val d = assignment.getOrElse(t) { -1 }
            if (d in detectionBoxes.indices) {
                val iou = trackBoxes[t].iou(detectionBoxes[d])
                if (iou >= iouThreshold && iou > 0f) matches[t] = d
            }
        }
        return matches
    }

    /** Kept for tests and tuning: absolute difference helper. */
    internal fun distance(a: Float, b: Float): Float = abs(a - b)
}
