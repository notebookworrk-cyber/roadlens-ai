package com.roadlens.ai.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import com.roadlens.engine.inference.YoloSegConfig
import com.roadlens.engine.inference.YoloSegPostProcessor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Real on-device inference with ONNX Runtime for a YOLOv8/YOLO11 segmentation
 * export. Input is NCHW float32 in [0, 1]; outputs are the standard
 * `[1, 4 + classes + 32, anchors]` predictions and `[1, 32, 160, 160]`
 * prototypes.
 *
 * The weights are a runtime asset. If loading fails, the segmenter reports it
 * and returns no detections - never fabricated ones.
 */
class OrtVehicleSegmenter(
    context: Context,
    private val assetName: String = "models/vehicle_seg.onnx",
) : VehicleSegmenter {

    private val environment: OrtEnvironment = OrtEnvironment.getEnvironment()
    private var session: OrtSession? = null
    private var loadError: String? = null

    private val inputWidth: Int
    private val inputHeight: Int
    private val inputName: String

    override val modelName: String = "YOLOv8n-seg (ONNX Runtime)"

    init {
        var width = 640
        var height = 640
        var name = "images"
        try {
            val options = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }
            val created = context.assets.open(assetName).use { stream ->
                environment.createSession(stream.readBytes(), options)
            }
            session = created
            name = created.inputNames.first()
            val info = created.inputInfo[name]?.info as? ai.onnxruntime.TensorInfo
            val shape = info?.shape
            if (shape != null && shape.size == 4) {
                if (shape[3] > 0) {
                    // NCHW
                    width = shape[3].toInt()
                    height = shape[2].toInt()
                } else if (shape[1] > 0) {
                    width = shape[1].toInt()
                    height = shape[2].toInt()
                }
            }
        } catch (t: Throwable) {
            loadError = t.message ?: t.javaClass.simpleName
            session = null
        }
        inputWidth = width
        inputHeight = height
        inputName = name
    }

    override val isReady: Boolean get() = session != null

    override val status: String
        get() = if (session != null) {
            "YOLOv8n-seg ONNX loaded from assets/$assetName (${inputWidth}x$inputHeight input)"
        } else {
            "Model not installed (assets/$assetName). ${loadError ?: ""}".trim()
        }

    override suspend fun segment(bitmap: Bitmap, confidenceThreshold: Float): SegmentationFrame =
        withContext(Dispatchers.Default) {
            val ortSession = session ?: return@withContext SegmentationFrame(emptyList(), 0L)

            val padded = letterbox(bitmap, inputWidth, inputHeight)
            val pixels = IntArray(inputWidth * inputHeight)
            padded.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)
            padded.recycle()

            val buffer = java.nio.FloatBuffer.allocate(3 * inputWidth * inputHeight)
            for (channel in 0..2) {
                for (pixel in pixels) {
                    val value = when (channel) {
                        0 -> (pixel shr 16) and 0xFF
                        1 -> (pixel shr 8) and 0xFF
                        else -> pixel and 0xFF
                    }
                    buffer.put(value / 255f)
                }
            }
            buffer.rewind()

            OnnxTensor.createTensor(
                environment,
                buffer,
                longArrayOf(1, 3, inputHeight.toLong(), inputWidth.toLong()),
            ).use { input ->
                val start = SystemClock.elapsedRealtime()
                ortSession.run(mapOf(inputName to input)).use { result ->
                    val inferenceMs = SystemClock.elapsedRealtime() - start

                    val tensors = result.map { it.value as OnnxTensor }
                    val predictionsTensor = tensors.firstOrNull { it.info.shape.size == 3 }
                        ?: return@withContext SegmentationFrame(emptyList(), inferenceMs)
                    val protosTensor = tensors.firstOrNull { it.info.shape.size == 4 }
                        ?: return@withContext SegmentationFrame(emptyList(), inferenceMs)

                    val predictionShape = predictionsTensor.info.shape
                    val protoShape = protosTensor.info.shape
                    val anchors = predictionShape[2].toInt()
                    val channels = predictionShape[1].toInt()
                    val maskDimensions = protoShape[1].toInt()
                    val protoHeight = protoShape[2].toInt()
                    val protoWidth = protoShape[3].toInt()
                    val numClasses = channels - 4 - maskDimensions
                    if (numClasses <= 0) return@withContext SegmentationFrame(emptyList(), inferenceMs)

                    val predictions = predictionsTensor.floatBuffer.let { buf ->
                        FloatArray(buf.remaining()).also { buf.get(it) }
                    }
                    val protos = protosTensor.floatBuffer.let { buf ->
                        FloatArray(buf.remaining()).also { buf.get(it) }
                    }

                    val config = YoloSegConfig(
                        inputSize = inputWidth,
                        numClasses = numClasses,
                        maskDimensions = maskDimensions,
                        protoHeight = protoHeight,
                        protoWidth = protoWidth,
                        confidenceThreshold = confidenceThreshold,
                        vehicleClassIds = setOf(2, 3, 5, 7),
                        classNames = mapOf(
                            2 to "Car",
                            3 to "Motorcycle",
                            5 to "Bus",
                            7 to "Truck",
                        ),
                    )
                    val detections = YoloSegPostProcessor.process(
                        predictions = predictions,
                        protos = protos,
                        anchors = anchors,
                        config = config,
                        imageWidth = bitmap.width,
                        imageHeight = bitmap.height,
                    )
                    SegmentationFrame(detections, inferenceMs)
                }
            }
        }

    override fun close() {
        runCatching { session?.close() }
        session = null
    }

    private fun letterbox(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val scale = min(targetWidth.toFloat() / source.width, targetHeight.toFloat() / source.height)
        val width = (source.width * scale).roundToInt().coerceAtLeast(1)
        val height = (source.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, width, height, true)
        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        Canvas(output).apply {
            drawColor(Color.BLACK)
            drawBitmap(scaled, (targetWidth - width) / 2f, (targetHeight - height) / 2f, null)
        }
        if (scaled !== source) scaled.recycle()
        return output
    }
}
