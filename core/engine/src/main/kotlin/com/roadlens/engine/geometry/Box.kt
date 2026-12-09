package com.roadlens.engine.geometry

import kotlin.math.max
import kotlin.math.min

/** Axis-aligned rectangle in pixel coordinates. */
data class Box(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = max(0f, right - left)
    val height: Float get() = max(0f, bottom - top)
    val area: Float get() = width * height
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val aspectRatio: Float get() = if (height <= 0f) 0f else width / height

    fun iou(other: Box): Float {
        val interLeft = max(left, other.left)
        val interTop = max(top, other.top)
        val interRight = min(right, other.right)
        val interBottom = min(bottom, other.bottom)
        val inter = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val union = area + other.area - inter
        return if (union <= 0f) 0f else inter / union
    }

    fun clipTo(imageWidth: Int, imageHeight: Int): Box = Box(
        left.coerceIn(0f, imageWidth.toFloat()),
        top.coerceIn(0f, imageHeight.toFloat()),
        right.coerceIn(0f, imageWidth.toFloat()),
        bottom.coerceIn(0f, imageHeight.toFloat()),
    )

    fun scale(scaleX: Float, scaleY: Float): Box =
        Box(left * scaleX, top * scaleY, right * scaleX, bottom * scaleY)

    companion object {
        fun fromCenter(centerX: Float, centerY: Float, width: Float, height: Float): Box =
            Box(centerX - width / 2f, centerY - height / 2f, centerX + width / 2f, centerY + height / 2f)
    }
}
