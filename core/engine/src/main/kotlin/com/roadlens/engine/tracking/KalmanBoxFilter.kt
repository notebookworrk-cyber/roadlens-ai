package com.roadlens.engine.tracking

import com.roadlens.engine.geometry.Box
import kotlin.math.max

/**
 * 8-dimensional Kalman filter over [cx, cy, aspect, height, vx, vy, va, vh],
 * following the SORT / ByteTrack formulation with a constant-velocity model.
 */
class KalmanBoxFilter(initialBox: Box) {
    private val x = DoubleArray(8)
    private var p = Array(8) { DoubleArray(8) }
    private val f = Array(8) { i -> DoubleArray(8) { j -> if (i == j) 1.0 else 0.0 } }
    private val h = Array(4) { i -> DoubleArray(8) { j -> if (i == j) 1.0 else 0.0 } }

    private val stdWeightPosition = 1.0 / 20.0
    private val stdWeightVelocity = 1.0 / 160.0

    init {
        val w = max(initialBox.width, 1e-3f).toDouble()
        val height = max(initialBox.height, 1e-3f).toDouble()
        x[0] = initialBox.centerX.toDouble()
        x[1] = initialBox.centerY.toDouble()
        x[2] = w / height
        x[3] = height
        x[4] = 0.0
        x[5] = 0.0
        x[6] = 0.0
        x[7] = 0.0

        f[0][4] = 1.0
        f[1][5] = 1.0
        f[2][6] = 1.0
        f[3][7] = 1.0

        val std = doubleArrayOf(
            2 * stdWeightPosition * height,
            2 * stdWeightPosition * height,
            1e-2,
            2 * stdWeightPosition * height,
            10 * stdWeightVelocity * height,
            10 * stdWeightVelocity * height,
            1e-5,
            10 * stdWeightVelocity * height,
        )
        for (i in 0 until 8) p[i][i] = std[i] * std[i]
    }

    /** Advances the state by one frame and returns the predicted box. */
    fun predict(): Box {
        val height = x[3]
        val motionCov = Array(8) { i ->
            DoubleArray(8) { j ->
                if (i != j) 0.0 else when (i) {
                    0, 1, 3 -> (stdWeightPosition * height) * (stdWeightPosition * height)
                    2 -> 1e-2 * 1e-2
                    4, 5, 7 -> (stdWeightVelocity * height) * (stdWeightVelocity * height)
                    else -> 1e-5 * 1e-5
                }
            }
        }

        // x = F x
        val newX = matVec(f, x)
        for (i in 0 until 8) x[i] = newX[i]

        // P = F P F^T + Q
        val fp = matMul(f, p)
        val fpft = matMul(fp, transpose(f))
        for (i in 0 until 8) for (j in 0 until 8) p[i][j] = fpft[i][j] + motionCov[i][j]
        return box()
    }

    /** Corrects the prediction with a real detection box. */
    fun update(measured: Box) {
        val height = x[3]
        val measurementNoise = Array(4) { i ->
            DoubleArray(4) { j ->
                if (i != j) 0.0 else when (i) {
                    0, 1, 3 -> (stdWeightPosition * height) * (stdWeightPosition * height)
                    else -> (1e-2) * (1e-2)
                }
            }
        }

        val w = max(measured.width, 1e-3f).toDouble()
        val mh = max(measured.height, 1e-3f).toDouble()
        val z = doubleArrayOf(measured.centerX.toDouble(), measured.centerY.toDouble(), w / mh, mh)

        // y = z - H x
        val hx = matVec(h, x)
        val y = DoubleArray(4) { z[it] - hx[it] }

        // S = H P H^T + R
        val hp = matMul(h, p)
        val hphT = matMul(hp, transpose(h))
        val s = Array(4) { i -> DoubleArray(4) { j -> hphT[i][j] + measurementNoise[i][j] } }
        val sInv = inverse4(s) ?: return // singular; keep prediction

        // K = P H^T S^-1
        val ht = transpose(h)
        val pht = matMul(p, ht)
        val k = matMul(pht, sInv)

        // x = x + K y
        val ky = matVec(k, y)
        for (i in 0 until 8) x[i] += ky[i]

        // P = (I - K H) P
        val kh = matMul(k, h)
        val identityMinusKh = Array(8) { i -> DoubleArray(8) { j -> (if (i == j) 1.0 else 0.0) - kh[i][j] } }
        p = matMul(identityMinusKh, p)
    }

    fun box(): Box {
        val height = max(x[3], 1e-3)
        val width = max(x[2] * height, 1e-3)
        return Box.fromCenter(x[0].toFloat(), x[1].toFloat(), width.toFloat(), height.toFloat())
    }

    private fun matMul(a: Array<DoubleArray>, b: Array<DoubleArray>): Array<DoubleArray> {
        val n = a.size
        val m = b[0].size
        val k = b.size
        val out = Array(n) { DoubleArray(m) }
        for (i in 0 until n) for (j in 0 until m) {
            var sum = 0.0
            for (t in 0 until k) sum += a[i][t] * b[t][j]
            out[i][j] = sum
        }
        return out
    }

    private fun matVec(a: Array<DoubleArray>, v: DoubleArray): DoubleArray {
        val out = DoubleArray(a.size)
        for (i in a.indices) {
            var sum = 0.0
            for (j in v.indices) sum += a[i][j] * v[j]
            out[i] = sum
        }
        return out
    }

    private fun transpose(a: Array<DoubleArray>): Array<DoubleArray> {
        val out = Array(a[0].size) { DoubleArray(a.size) }
        for (i in a.indices) for (j in a[0].indices) out[j][i] = a[i][j]
        return out
    }

    /** Gauss-Jordan inversion with partial pivoting; null if singular. */
    private fun inverse4(matrix: Array<DoubleArray>): Array<DoubleArray>? {
        val n = 4
        val a = Array(n) { i -> DoubleArray(2 * n) { j ->
            when {
                j < n -> matrix[i][j]
                j - n == i -> 1.0
                else -> 0.0
            }
        } }
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) if (kotlin.math.abs(a[row][col]) > kotlin.math.abs(a[pivot][col])) pivot = row
            if (kotlin.math.abs(a[pivot][col]) < 1e-12) return null
            if (pivot != col) {
                val tmp = a[pivot]
                a[pivot] = a[col]
                a[col] = tmp
            }
            val div = a[col][col]
            for (j in 0 until 2 * n) a[col][j] /= div
            for (row in 0 until n) {
                if (row == col) continue
                val factor = a[row][col]
                if (factor == 0.0) continue
                for (j in 0 until 2 * n) a[row][j] -= factor * a[col][j]
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> a[i][j + n] } }
    }
}
