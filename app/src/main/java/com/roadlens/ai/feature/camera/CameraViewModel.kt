package com.roadlens.ai.feature.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import androidx.camera.core.ImageProxy
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roadlens.ai.data.RoadLensSettings
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.data.model.VehicleRecord
import com.roadlens.ai.di.AppContainer
import com.roadlens.ai.vision.OverlayOptions
import com.roadlens.ai.vision.OverlayRenderer
import com.roadlens.ai.vision.SnapshotUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraUiState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val frame: Bitmap? = null,
    val fps: Float = 0f,
    val latencyMs: Long = 0,
    val vehicleCount: Int = 0,
    val analyzedFrames: Int = 0,
    val error: String? = null,
    val modelReady: Boolean = false,
    val modelStatus: String = "",
    val overlayOptions: OverlayOptions = OverlayOptions(),
    val savedSessionId: String? = null,
    val snapshotPath: String? = null,
)

class CameraViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(
        CameraUiState(
            modelReady = container.segmenter.isReady,
            modelStatus = container.modelStatus(),
        ),
    )
    val state: StateFlow<CameraUiState> = _state.asStateFlow()

    @Volatile
    private var busy = false
    private var frameIndex = 0L
    private var startedAt = 0L
    private var totalLatencyMs = 0L
    private val frameTimestamps = ArrayDeque<Long>()

    @Volatile
    private var settings = RoadLensSettings()

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings = it }
        }
    }

    fun start() {
        if (_state.value.running) return
        container.analyzer.reset()
        startedAt = SystemClock.elapsedRealtime()
        frameIndex = 0L
        totalLatencyMs = 0L
        frameTimestamps.clear()
        _state.update {
            it.copy(
                running = true,
                paused = false,
                analyzedFrames = 0,
                vehicleCount = 0,
                fps = 0f,
                latencyMs = 0,
                savedSessionId = null,
                snapshotPath = null,
                error = null,
            )
        }
    }

    fun pause() = _state.update { it.copy(paused = true) }

    fun resume() = _state.update { it.copy(paused = false) }

    fun stop() {
        if (!_state.value.running) return
        _state.update { it.copy(running = false, paused = false) }

        val frames = frameIndex
        if (frames == 0L) return
        val frame = _state.value.frame
        val summaries = container.analyzer.summaries()
        val duration = SystemClock.elapsedRealtime() - startedAt
        val totalLatency = totalLatencyMs
        val mode = settings.performanceMode.label
        val modelName = container.segmenter.modelName

        // App-scoped so a session survives navigating away from the screen.
        container.applicationScope.launch {
            val sessionId = container.newSessionId()
            val vehicles = summaries.map { summary ->
                val snapshotPath = frame?.let {
                    SnapshotUtil.saveVehicleCrop(
                        repository = container.sessionRepository,
                        frame = it,
                        box = summary.bestBox,
                        name = "$sessionId-track${summary.trackId}",
                    )
                }
                VehicleRecord(
                    trackId = summary.trackId,
                    className = summary.className,
                    confidence = summary.confidence,
                    mainColor = summary.color?.dominant?.label ?: "Unknown",
                    secondaryColor = summary.color?.secondary?.label,
                    metallic = summary.color?.metallic ?: false,
                    colorConfidence = summary.color?.confidence ?: 0f,
                    plate = summary.plate?.validation?.normalized,
                    plateStatus = summary.plate?.validation?.status?.name,
                    plateFormatConfidence = summary.plate?.validation?.formatConfidence ?: 0f,
                    ocrConfidence = summary.plate?.ocrConfidence,
                    bodyStyle = summary.description?.bodyStyle ?: "Unknown",
                    description = summary.description?.appearance ?: "",
                    snapshotPath = snapshotPath,
                    firstSeenMs = summary.firstSeenMs,
                    lastSeenMs = summary.lastSeenMs,
                    framesSeen = summary.framesSeen,
                )
            }
            val session = AnalysisSession(
                id = sessionId,
                createdAt = System.currentTimeMillis(),
                source = "camera",
                durationMs = duration,
                framesProcessed = frames.toInt(),
                inferenceMsTotal = totalLatency,
                vehicles = vehicles,
                notes = listOf(
                    "Model: $modelName",
                    "Mode: $mode",
                    "All processing on device; no frames uploaded.",
                ),
            )
            container.sessionRepository.save(session)
            _state.update { it.copy(savedSessionId = sessionId) }
        }
    }

    fun onFrame(imageProxy: ImageProxy) {
        val current = _state.value
        if (!current.running || current.paused || busy) {
            imageProxy.close()
            return
        }
        busy = true
        viewModelScope.launch {
            var source: Bitmap? = null
            try {
                val converted = withContext(Dispatchers.Default) {
                    val bitmap = imageProxy.toBitmap()
                    val rotated = if (imageProxy.imageInfo.rotationDegrees == 0) {
                        bitmap
                    } else {
                        bitmap.rotated(imageProxy.imageInfo.rotationDegrees)
                    }
                    val maxWidth = settings.performanceMode.processingWidth
                    if (rotated.width > maxWidth) rotated.scaledToWidth(maxWidth) else rotated
                }
                source = converted
                val timestamp = SystemClock.elapsedRealtime() - startedAt
                val analysis = container.analyzer.analyze(
                    bitmap = converted,
                    frameIndex = frameIndex++,
                    timestampMs = timestamp,
                    confidenceThreshold = settings.detectionSensitivity,
                )
                totalLatencyMs += analysis.inferenceMs

                val overlay = converted.copy(Bitmap.Config.ARGB_8888, true)
                Canvas(overlay).let { canvas ->
                    OverlayRenderer.draw(canvas, analysis, _state.value.overlayOptions)
                }

                frameTimestamps.addLast(SystemClock.elapsedRealtime())
                while (frameTimestamps.size > 10) frameTimestamps.removeFirst()
                val fps = if (frameTimestamps.size > 1) {
                    (frameTimestamps.size - 1) * 1000f /
                        (frameTimestamps.last() - frameTimestamps.first()).coerceAtLeast(1)
                } else {
                    0f
                }

                _state.update {
                    it.copy(
                        frame = overlay,
                        fps = fps,
                        latencyMs = analysis.inferenceMs,
                        vehicleCount = analysis.vehicles.size,
                        analyzedFrames = frameIndex.toInt(),
                    )
                }
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: t.javaClass.simpleName) }
            } finally {
                source?.recycle()
                busy = false
                imageProxy.close()
            }
        }
    }

    fun captureSnapshot() {
        val frame = _state.value.frame ?: return
        viewModelScope.launch {
            val path = container.sessionRepository.saveSnapshot(frame, "snapshot-${System.currentTimeMillis()}")
            _state.update { it.copy(snapshotPath = path) }
        }
    }

    fun updateOverlays(transform: (OverlayOptions) -> OverlayOptions) {
        _state.update { it.copy(overlayOptions = transform(it.overlayOptions)) }
    }

    private fun Bitmap.rotated(degrees: Int): Bitmap {
        if (degrees == 0) return this
        val matrix = android.graphics.Matrix().apply { postRotate(degrees.toFloat()) }
        val result = Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        if (result !== this) recycle()
        return result
    }

    private fun Bitmap.scaledToWidth(targetWidth: Int): Bitmap {
        if (width <= targetWidth) return this
        val ratio = targetWidth.toFloat() / width
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
        if (scaled !== this) recycle()
        return scaled
    }
}
