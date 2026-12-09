package com.roadlens.ai.vision

import com.roadlens.engine.geometry.Box
import com.roadlens.engine.mask.Mask
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Samples source pixels that fall inside a segmentation mask without
 * rasterising a full-resolution mask buffer.
 */
object MaskSampling {

    fun collect(
        pixels: IntArray,
        width: Int,
        height: Int,
        mask: Mask,
        maskBox: Box,
        threshold: Float = 0.5f,
        maxSamples: Int = 8000,
    ): List<Int> {
        require(pixels.size == width * height) { "Pixel buffer does not match dimensions" }
        if (maskBox.width <= 0f || maskBox.height <= 0f) return emptyList()

        val stride = max(1, ceil(sqrt(mask.data.size.toDouble() / maxSamples)).toInt())
        val out = ArrayList<Int>(min(maxSamples, mask.data.size))
        var my = 0
        while (my < mask.height) {
            var mx = 0
            while (mx < mask.width) {
                if (mask[mx, my] >= threshold) {
                    val x = maskBox.left + (mx + 0.5f) / mask.width * maskBox.width
                    val y = maskBox.top + (my + 0.5f) / mask.height * maskBox.height
                    val ix = x.toInt()
                    val iy = y.toInt()
                    if (ix in 0 until width && iy in 0 until height) {
                        out.add(pixels[iy * width + ix])
                    }
                }
                mx += stride
            }
            my += stride
        }
        return out
    }
}
