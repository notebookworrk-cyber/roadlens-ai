package com.roadlens.engine.inference

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.FloatBuffer
import javax.imageio.ImageIO
import kotlin.math.min
import kotlin.math.roundToInt
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Optional integration test: runs a real YOLOv8n-seg ONNX export through ONNX
 * Runtime on a real image. It is skipped unless the model and image exist
 * locally (they are not committed weights).
 *
 * Usage:
 *   gradle :core:engine:test --tests "*RealModelInferenceTest*" \
 *     -Droadlens.model=D:/roadlens-tools/models/yolov8n-seg.onnx \
 *     -Droadlens.image=D:/roadlens-tools/models/bus.jpg
 */
class RealModelInferenceTest {

    @Test
    fun `runs a real YOLOv8n-seg ONNX model on a traffic image`() {
        val modelFile = File(System.getProperty("roadlens.model") ?: "D:/roadlens-tools/models/yolov8n-seg.onnx")
        val imageFile = File(System.getProperty("roadlens.image") ?: "D:/roadlens-tools/models/bus.jpg")
        assumeTrue("Model file not present: ${modelFile.absolutePath}", modelFile.exists())
        assumeTrue("Image file not present: ${imageFile.absolutePath}", imageFile.exists())

        val environment = OrtEnvironment.getEnvironment()
        OrtSession.SessionOptions().use { options ->
            environment.createSession(modelFile.absolutePath, options).use { session ->
                println("MODEL inputs=${session.inputNames} outputs=${session.outputNames}")

                val image = ImageIO.read(imageFile)
                val size = 640
                val scale = min(size.toDouble() / image.width, size.toDouble() / image.height)
                val scaledWidth = (image.width * scale).roundToInt()
                val scaledHeight = (image.height * scale).roundToInt()
                val padX = (size - scaledWidth) / 2
                val padY = (size - scaledHeight) / 2

                val buffer = FloatBuffer.allocate(3 * size * size)
                for (channel in 0..2) {
                    for (y in 0 until size) {
                        for (x in 0 until size) {
                            val sx = x - padX
                            val sy = y - padY
                            var value = 0f
                            if (sx in 0 until scaledWidth && sy in 0 until scaledHeight) {
                                val px = (sx / scale).toInt().coerceIn(0, image.width - 1)
                                val py = (sy / scale).toInt().coerceIn(0, image.height - 1)
                                val rgb = image.getRGB(px, py)
                                value = when (channel) {
                                    0 -> ((rgb shr 16) and 0xFF) / 255f
                                    1 -> ((rgb shr 8) and 0xFF) / 255f
                                    else -> (rgb and 0xFF) / 255f
                                }
                            }
                            buffer.put(value)
                        }
                    }
                }
                buffer.rewind()

                OnnxTensor.createTensor(
                    environment,
                    buffer,
                    longArrayOf(1, 3, size.toLong(), size.toLong()),
                ).use { input ->
                    session.run(mapOf(session.inputNames.first() to input)).use { result ->
                        val tensors = result.map { it.value as OnnxTensor }
                        tensors.forEach { tensor ->
                            println("OUTPUT shape=${tensor.info.shape.contentToString()}")
                        }
                        val predictionsTensor = tensors.first { it.info.shape.size == 3 }
                        val protosTensor = tensors.first { it.info.shape.size == 4 }

                        val predictionShape = predictionsTensor.info.shape
                        val protoShape = protosTensor.info.shape
                        val anchors = predictionShape[2].toInt()
                        val channels = predictionShape[1].toInt()
                        val maskDimensions = protoShape[1].toInt()
                        val protoHeight = protoShape[2].toInt()
                        val protoWidth = protoShape[3].toInt()
                        val numClasses = channels - 4 - maskDimensions

                        val predictions = predictionsTensor.floatBuffer.let { buf ->
                            FloatArray(buf.remaining()).also { buf.get(it) }
                        }
                        val protos = protosTensor.floatBuffer.let { buf ->
                            FloatArray(buf.remaining()).also { buf.get(it) }
                        }

                        val config = YoloSegConfig(
                            inputSize = size,
                            numClasses = numClasses,
                            maskDimensions = maskDimensions,
                            protoHeight = protoHeight,
                            protoWidth = protoWidth,
                            confidenceThreshold = 0.25f,
                        )
                        val detections = YoloSegPostProcessor.process(
                            predictions = predictions,
                            protos = protos,
                            anchors = anchors,
                            config = config,
                            imageWidth = image.width,
                            imageHeight = image.height,
                        )

                        detections.forEach { detection ->
                            println(
                                "DETECTION ${detection.detection.className} " +
                                    "score=${"%.3f".format(detection.detection.confidence)} " +
                                    "box=${detection.detection.box} mask=${detection.mask.width}x${detection.mask.height} " +
                                    "maskArea=${detection.mask.area()}",
                            )
                        }
                        assertThat(detections).isNotEmpty()
                        assertThat(detections.any { it.mask.area() > 0 }).isTrue()
                    }
                }
            }
        }
    }
}
