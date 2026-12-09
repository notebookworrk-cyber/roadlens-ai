package com.roadlens.ai.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import com.roadlens.engine.detection.SegmentedDetection
import com.roadlens.engine.inference.YoloSegConfig
import com.roadlens.engine.inference.YoloSegPostProcessor
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.Tensor
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate

data class SegmentationFrame(
    val detections: List<SegmentedDetection>,
    val inferenceMs: Long,
)

interface VehicleSegmenter {
    val modelName: String
    val isReady: Boolean
    val status: String
    suspend fun segment(bitmap: Bitmap, confidenceThreshold: Float = 0.25f): SegmentationFrame
    fun close()
}

/**
 * Real LiteRT/TFLite inference for a YOLO segmentation model.
 *
 * The model file is a runtime asset and is not committed to the repository.
 * When it is absent the segmenter reports that honestly and returns no
 * detections - it never fabricates output.
 */
class TfliteVehicleSegmenter(
    context: Context,
    private val assetName: String = "models/vehicle_seg.tflite",
    useGpu: Boolean = true,
) : VehicleSegmenter {

    private var interpreter: Interpreter? = null
    private var gpuDelegate: GpuDelegate? = null
    private var loadError: String? = null

    override val modelName: String = "YOLO segmentation (LiteRT/TFLite)"

    init {
        try {
            val options = Interpreter.Options().apply {
                setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(1, 4))
                setUseXNNPACK(true)
            }
            if (useGpu) {
                try {
                    if (CompatibilityList().isDelegateSupportedOnThisDevice) {
                        gpuDelegate = GpuDelegate()
                        options.addDelegate(gpuDelegate)
                    }
                } catch (_: Throwable) {
                    gpuDelegate = null
                }
            }
            interpreter = Interpreter(loadModel(context), options)
        } catch (t: Throwable) {
            loadError = t.message ?: t.javaClass.simpleName
            interpreter = null
            runCatching { gpuDelegate?.close() }
            gpuDelegate = null
        }
    }

    override val isReady: Boolean get() = interpreter != null

    override val status: String
        get() = if (interpreter != null) {
            "Model loaded from assets/$assetName"
        } else {
            "Model not installed (assets/$assetName). Add a YOLO segmentation .tflite model. ${loadError ?: ""}".trim()
        }

    override suspend fun segment(bitmap: Bitmap, confidenceThreshold: Float): SegmentationFrame =
        withContext(Dispatchers.Default) {
            val interp = interpreter ?: return@withContext SegmentationFrame(emptyList(), 0L)

            val inputTensor = interp.getInputTensor(0)
            val inputShape = inputTensor.shape()
            if (inputShape.size != 4 || inputShape[3] != 3) {
                return@withContext SegmentationFrame(emptyList(), 0L)
            }
            val inputHeight = inputShape[1]
            val inputWidth = inputShape[2]
            val isFloatInput = inputTensor.dataType() == DataType.FLOAT32

            val padded = letterbox(bitmap, inputWidth, inputHeight)
            val pixels = IntArray(inputWidth * inputHeight)
            padded.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)
            padded.recycle()

            val bytesPerChannel = if (isFloatInput) 4 else 1
            val inputBuffer = ByteBuffer
                .allocateDirect(inputWidth * inputHeight * 3 * bytesPerChannel)
                .order(ByteOrder.nativeOrder())
            for (pixel in pixels) {
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                if (isFloatInput) {
                    inputBuffer.putFloat(r / 255f)
                    inputBuffer.putFloat(g / 255f)
                    inputBuffer.putFloat(b / 255f)
                } else {
                    inputBuffer.put(r.toByte())
                    inputBuffer.put(g.toByte())
                    inputBuffer.put(b.toByte())
                }
            }
            inputBuffer.rewind()

            val out0Tensor = interp.getOutputTensor(0)
            val out1Tensor = interp.getOutputTensor(1)
            val out0Shape = out0Tensor.shape()
            val out1Shape = out1Tensor.shape()
            if (out0Shape.size != 3 || out1Shape.size != 4) {
                return@withContext SegmentationFrame(emptyList(), 0L)
            }
            val channels = out0Shape[1]
            val anchors = out0Shape[2]
            val maskDimensions = out1Shape[1]
            val protoHeight = out1Shape[2]
            val protoWidth = out1Shape[3]
            val numClasses = channels - 4 - maskDimensions
            if (numClasses <= 0 || maskDimensions <= 0) {
                return@withContext SegmentationFrame(emptyList(), 0L)
            }

            val out0 = allocateOutput(out0Tensor)
            val out1 = allocateOutput(out1Tensor)

            val start = SystemClock.elapsedRealtime()
            interp.run(inputBuffer, mapOf(0 to out0, 1 to out1))
            val inferenceMs = SystemClock.elapsedRealtime() - start

            val predictions = toFloatArray(out0, out0Tensor)
            val protos = toFloatArray(out1, out1Tensor)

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

    override fun close() {
        runCatching { interpreter?.close() }
        interpreter = null
        runCatching { gpuDelegate?.close() }
        gpuDelegate = null
    }

    private fun allocateOutput(tensor: Tensor): Any {
        val elements = tensor.numElements()
        return when (tensor.dataType()) {
            DataType.FLOAT32 -> FloatArray(elements)
            DataType.UINT8 -> ByteBuffer.allocateDirect(elements).order(ByteOrder.nativeOrder())
            else -> throw IllegalStateException("Unsupported output type ${tensor.dataType()}")
        }
    }

    private fun toFloatArray(value: Any, tensor: Tensor): FloatArray = when (value) {
        is FloatArray -> value
        is ByteBuffer -> {
            val params = tensor.quantizationParams()
            FloatArray(tensor.numElements()) { index ->
                ((value.get(index).toInt() and 0xFF) - params.zeroPoint) * params.scale
            }
        }
        else -> FloatArray(0)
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

    private fun loadModel(context: Context): MappedByteBuffer {
        context.assets.openFd(assetName).use { descriptor ->
            FileInputStream(descriptor.fileDescriptor).use { stream ->
                stream.channel.use { channel ->
                    return channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        descriptor.startOffset,
                        descriptor.declaredLength,
                    )
                }
            }
        }
    }
}
