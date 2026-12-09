package com.roadlens.ai.feature.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VideoLabUiState(
    val videoName: String? = null,
    val processing: Boolean = false,
    val progress: Float = 0f,
    val preview: Bitmap? = null,
    val framesProcessed: Int = 0,
    val vehiclesDetected: Int = 0,
    val latencyMs: Long = 0,
    val summary: List<String> = emptyList(),
    val savedSessionId: String? = null,
    val error: String? = null,
)

class VideoLabViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(VideoLabUiState())
    val state: StateFlow<VideoLabUiState> = _state.asStateFlow()

    private var pendingUri: Uri? = null
    private var job: Job? = null

    @Volatile
    private var settings = RoadLensSettings()

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings = it }
        }
    }

    fun chooseVideo(context: Context, uri: Uri) {
        pendingUri = uri
        val name = queryDisplayName(context, uri)
        _state.update {
            it.copy(
                videoName = name,
                preview = null,
                summary = emptyList(),
                savedSessionId = null,
                progress = 0f,
                framesProcessed = 0,
                vehiclesDetected = 0,
                error = null,
            )
        }
    }

    fun process(context: Context) {
        val uri = pendingUri ?: return
        if (_state.value.processing) return

        job = viewModelScope.launch {
            _state.update { it.copy(processing = true, error = null, progress = 0f, summary = emptyList(), savedSessionId = null) }
            container.analyzer.reset()
            val retriever = MediaMetadataRetriever()
            try {
                withContext(Dispatchers.IO) { retriever.setDataSource(context, uri) }
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                if (durationMs <= 0L) {
                    _state.update { it.copy(error = "Video duration could not be read", processing = false) }
                    return@launch
                }

                val intervalMs = settings.performanceMode.videoSampleIntervalMs
                var timeMs = 0L
                var frameIndex = 0L
                var totalLatency = 0L

                while (timeMs < durationMs) {
                    ensureActive()
                    val bitmap = withContext(Dispatchers.IO) {
                        retriever.getFrameAtTime(timeMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST)
                    }
                    if (bitmap == null) {
                        timeMs += intervalMs
                        continue
                    }
                    val analysis = container.analyzer.analyze(
                        bitmap = bitmap,
                        frameIndex = frameIndex,
                        timestampMs = timeMs,
                        confidenceThreshold = settings.detectionSensitivity,
                    )
                    totalLatency += analysis.inferenceMs

                    val overlay = bitmap.copy(Bitmap.Config.ARGB_8888, true)
                    Canvas(overlay).let { canvas ->
                        OverlayRenderer.draw(canvas, analysis, OverlayOptions())
                    }
                    bitmap.recycle()

                    _state.update {
                        it.copy(
                            progress = (timeMs.toFloat() / durationMs).coerceIn(0f, 1f),
                            preview = overlay,
                            framesProcessed = (frameIndex + 1).toInt(),
                            vehiclesDetected = container.analyzer.summaries().size,
                            latencyMs = analysis.inferenceMs,
                        )
                    }
                    frameIndex++
                    timeMs += intervalMs
                }

                saveSession(durationMs, frameIndex.toInt(), totalLatency)
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message ?: t.javaClass.simpleName) }
            } finally {
                retriever.release()
                _state.update { it.copy(processing = false) }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _state.update { it.copy(processing = false) }
    }

    private suspend fun saveSession(durationMs: Long, frames: Int, totalLatency: Long) {
        val sessionId = container.newSessionId()
        val preview = _state.value.preview
        val summaries = container.analyzer.summaries()
        val vehicles = summaries.map { summary ->
            val snapshotPath = preview?.let {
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
            source = "video",
            sourceName = _state.value.videoName,
            durationMs = durationMs,
            framesProcessed = frames,
            inferenceMsTotal = totalLatency,
            vehicles = vehicles,
            notes = listOf(
                "Frames sampled every ${settings.performanceMode.videoSampleIntervalMs} ms (${settings.performanceMode.label} mode).",
                "Model: ${container.segmenter.modelName}",
                "All processing on device; no video uploaded.",
            ),
        )
        container.sessionRepository.save(session)
        _state.update {
            it.copy(
                savedSessionId = sessionId,
                summary = listOf(
                    "${vehicles.size} unique tracked vehicles",
                    "${vehicles.count { v -> v.plate != null }} with plate candidates",
                    "${if (frames == 0) 0 else totalLatency / frames} ms average latency",
                ),
            )
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}
