package com.roadlens.ai.vision

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Rect
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc

/**
 * Classical-CV plate candidate locator. It is a heuristic region proposer, not
 * a trained detector: Sobel edges -> morphology -> contours -> aspect/area
 * filtering. OCR and format validation decide whether a candidate is a plate.
 */
object OpenCvPlateLocator {

    fun locate(source: Bitmap, maxCandidates: Int = 3): List<Bitmap> {
        if (source.width < 32 || source.height < 16) return emptyList()
        val rgba = Mat()
        val gray = Mat()
        val gradient = Mat()
        val closed = Mat()
        val contours = ArrayList<MatOfPoint>()
        val hierarchy = Mat()
        try {
            Utils.bitmapToMat(source, rgba)
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.equalizeHist(gray, gray)
            Imgproc.GaussianBlur(gray, gray, Size(5.0, 5.0), 0.0)

            // Horizontal-gradient emphasis: plates are dense vertical edges.
            val sobel = Mat()
            try {
                Imgproc.Sobel(gray, sobel, org.opencv.core.CvType.CV_32F, 1, 0, 3)
                Core.convertScaleAbs(sobel, gradient)
            } finally {
                sobel.release()
            }
            Imgproc.threshold(gradient, gradient, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            val kernel = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(17.0, 5.0))
            try {
                Imgproc.morphologyEx(gradient, closed, Imgproc.MORPH_CLOSE, kernel)
            } finally {
                kernel.release()
            }

            Imgproc.findContours(closed, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)

            val imageArea = source.width.toDouble() * source.height
            val rects = contours.map { Imgproc.boundingRect(it) }
                .filter { rect ->
                    val aspect = rect.width.toDouble() / rect.height.coerceAtLeast(1)
                    val area = rect.width.toDouble() * rect.height
                    aspect in 1.8..6.5 && area > imageArea * 0.01 && rect.width >= 40
                }
                .sortedByDescending { it.width * it.height }
                .take(maxCandidates * 2)

            // Remove near-duplicate boxes by simple containment.
            val distinct = mutableListOf<Rect>()
            for (rect in rects) {
                if (distinct.none { existing -> overlapRatio(existing, rect) > 0.5 }) distinct.add(rect)
            }

            return distinct.take(maxCandidates).mapNotNull { rect -> cropAndUpscale(source, rect) }
        } catch (_: Throwable) {
            return emptyList()
        } finally {
            contours.forEach { it.release() }
            rgba.release()
            gray.release()
            gradient.release()
            closed.release()
            hierarchy.release()
        }
    }

    private fun overlapRatio(a: Rect, b: Rect): Double {
        val left = maxOf(a.x, b.x)
        val top = maxOf(a.y, b.y)
        val right = minOf(a.x + a.width, b.x + b.width)
        val bottom = minOf(a.y + a.height, b.y + b.height)
        if (right <= left || bottom <= top) return 0.0
        val intersection = (right - left).toDouble() * (bottom - top)
        return intersection / minOf(a.width.toDouble() * a.height, b.width.toDouble() * b.height)
    }

    private fun cropAndUpscale(source: Bitmap, rect: Rect): Bitmap? {
        val padX = 4
        val padY = 4
        val left = (rect.x - padX).coerceIn(0, source.width - 1)
        val top = (rect.y - padY).coerceIn(0, source.height - 1)
        val right = (rect.x + rect.width + padX).coerceIn(left + 1, source.width)
        val bottom = (rect.y + rect.height + padY).coerceIn(top + 1, source.height)
        val cropped = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
        val targetWidth = maxOf(320, cropped.width)
        val scale = targetWidth.toFloat() / cropped.width
        val targetHeight = (cropped.height * scale).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(cropped, targetWidth, targetHeight, true)
    }
}
