package com.roadlens.ai.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.roadlens.engine.detection.SegmentedDetection

data class OverlayOptions(
    val showMasks: Boolean = true,
    val showBoxes: Boolean = true,
    val showTrackIds: Boolean = true,
    val showPlates: Boolean = true,
    val showTrails: Boolean = false,
)

/**
 * Draws real analysis output (masks, boxes, IDs, trails, plate text) onto a
 * frame. It never draws placeholder detections: an empty analysis draws
 * nothing.
 */
object OverlayRenderer {

    private val palette = intArrayOf(
        Color.rgb(76, 201, 240),
        Color.rgb(128, 237, 153),
        Color.rgb(255, 200, 87),
        Color.rgb(255, 107, 107),
        Color.rgb(186, 134, 255),
        Color.rgb(255, 145, 77),
        Color.rgb(97, 218, 251),
        Color.rgb(244, 114, 182),
    )

    fun draw(canvas: Canvas, analysis: FrameAnalysis, options: OverlayOptions) {
        if (analysis.vehicles.isEmpty()) return

        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isFilterBitmap = true }
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            color = Color.BLACK
        }
        val labelBackground = Paint(Paint.ANTI_ALIAS_FLAG)
        val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
        }

        for (vehicle in analysis.vehicles) {
            val tracked = vehicle.tracked
            val color = palette[(tracked.trackId - 1).mod(palette.size)]

            if (options.showMasks) {
                val detection = bestDetection(analysis.detections, tracked.box)
                if (detection != null) drawMask(canvas, detection, color, 110, maskPaint)
            }

            if (options.showTrails && tracked.trail.size > 1) {
                trailPaint.color = color
                val path = Path()
                path.moveTo(tracked.trail.first().first, tracked.trail.first().second)
                for (point in tracked.trail.drop(1)) path.lineTo(point.first, point.second)
                canvas.drawPath(path, trailPaint)
            }

            if (options.showBoxes) {
                boxPaint.color = color
                canvas.drawRect(
                    RectF(tracked.box.left, tracked.box.top, tracked.box.right, tracked.box.bottom),
                    boxPaint,
                )
            }

            if (options.showTrackIds) {
                val label = buildString {
                    append('#')
                    append(tracked.trackId.toString().padStart(3, '0'))
                    append(' ')
                    append(tracked.className)
                }
                labelBackground.color = color
                val top = (tracked.box.top - 42f).coerceAtLeast(0f)
                canvas.drawRoundRect(
                    RectF(tracked.box.left, top, tracked.box.left + labelPaint.measureText(label) + 24f, top + 38f),
                    8f,
                    8f,
                    labelBackground,
                )
                canvas.drawText(label, tracked.box.left + 12f, top + 28f, labelPaint)
            }

            if (options.showPlates) {
                val plate = vehicle.plate?.validation?.normalized ?: continue
                val text = "$plate  ${statusLabel(vehicle)}"
                labelBackground.color = Color.argb(220, 0, 0, 0)
                val left = tracked.box.left
                val top = tracked.box.bottom + 6f
                canvas.drawRoundRect(
                    RectF(left, top, left + labelPaint.measureText(text) + 24f, top + 40f),
                    8f,
                    8f,
                    labelBackground,
                )
                labelPaint.color = Color.WHITE
                canvas.drawText(text, left + 12f, top + 29f, labelPaint)
                labelPaint.color = Color.BLACK
            }
        }
    }

    private fun statusLabel(vehicle: AnalyzedVehicle): String {
        val validation = vehicle.plate?.validation ?: return ""
        return when (validation.status) {
            com.roadlens.engine.plates.PlateStatus.HIGH_CONFIDENCE -> "verified format"
            com.roadlens.engine.plates.PlateStatus.BHARAT_SERIES -> "BH series"
            else -> "unverified"
        }
    }

    private fun bestDetection(detections: List<SegmentedDetection>, box: com.roadlens.engine.geometry.Box): SegmentedDetection? =
        detections.maxByOrNull { it.detection.box.iou(box) }?.takeIf { it.detection.box.iou(box) > 0.1f }

    private fun drawMask(canvas: Canvas, detection: SegmentedDetection, color: Int, alpha: Int, paint: Paint) {
        val mask = detection.mask
        if (mask.width == 0 || mask.height == 0) return
        val pixels = IntArray(mask.data.size) { index ->
            val a = (mask.data[index] * alpha).toInt().coerceIn(0, 255)
            (a shl 24) or (color and 0x00FFFFFF)
        }
        val bitmap = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, mask.width, 0, 0, mask.width, mask.height)
        canvas.drawBitmap(
            bitmap,
            null,
            RectF(
                detection.maskBox.left,
                detection.maskBox.top,
                detection.maskBox.right,
                detection.maskBox.bottom,
            ),
            paint,
        )
        bitmap.recycle()
    }
}
