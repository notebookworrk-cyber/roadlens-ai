package com.roadlens.engine.inference

import com.roadlens.engine.detection.Detection
import com.roadlens.engine.detection.SegmentedDetection
import com.roadlens.engine.detection.VehicleClasses
import com.roadlens.engine.geometry.Box
import com.roadlens.engine.mask.Mask
import kotlin.math.exp
import kotlin.math.min

data class YoloSegConfig(
    val inputSize: Int,
    val numClasses: Int,
    val maskDimensions: Int,
    val protoHeight: Int,
    val protoWidth: Int,
    val confidenceThreshold: Float = 0.25f,
    val iouThreshold: Float = 0.45f,
    val maskThreshold: Float = 0.5f,
    val vehicleClassIds: Set<Int> = setOf(2, 3, 5, 7),
    val classNames: Map<Int, String> = emptyMap(),
)

/**
 * Pure post-processing for YOLOv8/YOLO11 segmentation heads.
 *
 * predictions: [4 + numClasses + maskDimensions, anchors]
 * protos:      [maskDimensions, protoHeight, protoWidth]
 *
 * Boxes are returned in original-image coordinates after undoing the
 * letterbox transform. Masks are cropped to each detection at prototype
 * resolution and carry [SegmentedDetection.maskBox] for rendering.
 */
object YoloSegPostProcessor {

    fun process(
        predictions: FloatArray,
        protos: FloatArray,
        anchors: Int,
        config: YoloSegConfig,
        imageWidth: Int,
        imageHeight: Int,
        frameIndex: Long = 0,
        timestampMs: Long = 0,
    ): List<SegmentedDetection> {
        require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive" }
        require(predictions.size >= (4 + config.numClasses + config.maskDimensions) * anchors) {
            "Prediction tensor is smaller than expected"
        }
        require(protos.size >= config.maskDimensions * config.protoHeight * config.protoWidth) {
            "Prototype tensor is smaller than expected"
        }

        val letterboxScale = min(
            config.inputSize.toFloat() / imageWidth,
            config.inputSize.toFloat() / imageHeight,
        )
        val padX = (config.inputSize - imageWidth * letterboxScale) / 2f
        val padY = (config.inputSize - imageHeight * letterboxScale) / 2f

        data class Candidate(val box: Box, val score: Float, val classId: Int, val coefficients: FloatArray)

        val candidates = ArrayList<Candidate>()
        for (anchor in 0 until anchors) {
            var bestClass = -1
            var bestScore = 0f
            for (classIndex in 0 until config.numClasses) {
                val score = predictions[(4 + classIndex) * anchors + anchor]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = classIndex
                }
            }
            if (bestScore < config.confidenceThreshold) continue
            if (bestClass !in config.vehicleClassIds) continue

            val cx = predictions[anchor]
            val cy = predictions[anchors + anchor]
            val w = predictions[2 * anchors + anchor]
            val h = predictions[3 * anchors + anchor]
            if (w <= 0f || h <= 0f) continue

            val coefficients = FloatArray(config.maskDimensions) { m ->
                predictions[(4 + config.numClasses + m) * anchors + anchor]
            }
            candidates.add(
                Candidate(
                    box = Box(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f),
                    score = bestScore,
                    classId = bestClass,
                    coefficients = coefficients,
                ),
            )
        }

        // Class-agnostic NMS: vehicle classes rarely overlap legitimately.
        val kept = ArrayList<Candidate>()
        for (candidate in candidates.sortedByDescending { it.score }) {
            if (kept.none { it.box.iou(candidate.box) > config.iouThreshold }) kept.add(candidate)
        }

        val protoScaleX = config.protoWidth.toFloat() / config.inputSize
        val protoScaleY = config.protoHeight.toFloat() / config.inputSize

        return kept.mapNotNull { candidate ->
            val imageBox = Box(
                ((candidate.box.left - padX) / letterboxScale).coerceIn(0f, imageWidth.toFloat()),
                ((candidate.box.top - padY) / letterboxScale).coerceIn(0f, imageHeight.toFloat()),
                ((candidate.box.right - padX) / letterboxScale).coerceIn(0f, imageWidth.toFloat()),
                ((candidate.box.bottom - padY) / letterboxScale).coerceIn(0f, imageHeight.toFloat()),
            )
            if (imageBox.area <= 1f) return@mapNotNull null

            val left = (candidate.box.left * protoScaleX).toInt().coerceIn(0, config.protoWidth - 1)
            val top = (candidate.box.top * protoScaleY).toInt().coerceIn(0, config.protoHeight - 1)
            val right = (candidate.box.right * protoScaleX).toInt().coerceIn(left + 1, config.protoWidth)
            val bottom = (candidate.box.bottom * protoScaleY).toInt().coerceIn(top + 1, config.protoHeight)
            val maskWidth = right - left
            val maskHeight = bottom - top

            val maskData = FloatArray(maskWidth * maskHeight)
            var hasForeground = false
            for (y in 0 until maskHeight) {
                val protoRow = (top + y) * config.protoWidth
                for (x in 0 until maskWidth) {
                    var sum = 0f
                    val protoIndex = protoRow + left + x
                    for (m in 0 until config.maskDimensions) {
                        sum += candidate.coefficients[m] * protos[m * config.protoHeight * config.protoWidth + protoIndex]
                    }
                    val value = sigmoid(sum)
                    maskData[y * maskWidth + x] = value
                    if (value >= config.maskThreshold) hasForeground = true
                }
            }
            if (!hasForeground) return@mapNotNull null

            val className = config.classNames[candidate.classId]
                ?: VehicleClasses.cocoDisplayName(candidate.classId)
                ?: VehicleClasses.OTHER

            SegmentedDetection(
                detection = Detection(
                    box = imageBox,
                    classId = candidate.classId,
                    className = className,
                    confidence = candidate.score,
                    frameIndex = frameIndex,
                    timestampMs = timestampMs,
                ),
                mask = Mask(maskWidth, maskHeight, maskData),
                maskBox = imageBox,
            )
        }
    }

    private fun sigmoid(x: Float): Float = (1.0 / (1.0 + exp(-x.toDouble()))).toFloat()
}
