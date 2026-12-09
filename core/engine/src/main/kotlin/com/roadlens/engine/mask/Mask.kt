package com.roadlens.engine.mask

import com.roadlens.engine.geometry.Box
import kotlin.math.max
import kotlin.math.min

/**
 * Per-instance segmentation mask. Values are class probabilities in [0, 1],
 * one entry per pixel in row-major order.
 */
class Mask(
    val width: Int,
    val height: Int,
    val data: FloatArray,
) {
    init {
        require(width > 0 && height > 0) { "Mask dimensions must be positive" }
        require(data.size == width * height) {
            "Mask data size ${data.size} does not match ${width}x$height"
        }
    }

    operator fun get(x: Int, y: Int): Float = data[y * width + x]

    fun toBinary(threshold: Float = 0.5f): BooleanArray =
        BooleanArray(data.size) { data[it] >= threshold }

    fun area(threshold: Float = 0.5f): Int = data.count { it >= threshold }

    fun boundingBox(threshold: Float = 0.5f): Box? {
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (data[row + x] >= threshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) return null
        return Box(minX.toFloat(), minY.toFloat(), (maxX + 1).toFloat(), (maxY + 1).toFloat())
    }

    fun centroid(threshold: Float = 0.5f): Pair<Float, Float>? {
        var sumX = 0.0
        var sumY = 0.0
        var count = 0
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                if (data[row + x] >= threshold) {
                    sumX += x
                    sumY += y
                    count++
                }
            }
        }
        if (count == 0) return null
        return (sumX / count).toFloat() to (sumY / count).toFloat()
    }

    fun iou(other: Mask, threshold: Float = 0.5f): Float {
        require(width == other.width && height == other.height) { "Masks must have equal dimensions" }
        var intersection = 0
        var union = 0
        for (i in data.indices) {
            val a = data[i] >= threshold
            val b = other.data[i] >= threshold
            if (a && b) intersection++
            if (a || b) union++
        }
        return if (union == 0) 0f else intersection.toFloat() / union
    }

    /**
     * Crops the mask to [box] (clamped to the mask bounds), preserving
     * probability values. Returns null when the box is empty.
     */
    fun crop(box: Box): Mask? {
        val left = max(0, box.left.toInt())
        val top = max(0, box.top.toInt())
        val right = min(width, box.right.toInt())
        val bottom = min(height, box.bottom.toInt())
        if (right <= left || bottom <= top) return null
        val w = right - left
        val h = bottom - top
        val out = FloatArray(w * h)
        for (y in 0 until h) {
            val srcRow = (top + y) * width + left
            val dstRow = y * w
            System.arraycopy(data, srcRow, out, dstRow, w)
        }
        return Mask(w, h, out)
    }

    companion object {
        fun fromBinary(binary: BooleanArray, width: Int, height: Int): Mask {
            require(binary.size == width * height)
            return Mask(width, height, FloatArray(binary.size) { if (binary[it]) 1f else 0f })
        }
    }
}
