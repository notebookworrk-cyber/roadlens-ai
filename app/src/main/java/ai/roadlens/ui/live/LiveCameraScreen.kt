package ai.roadlens.ui.live

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.roadlens.data.session.SessionEntity
import ai.roadlens.data.session.SessionRepository
import ai.roadlens.data.settings.SettingsRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class CameraState { IDLE, RUNNING, PAUSED }

class LiveCameraViewModel(
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _cameraState = MutableStateFlow(CameraState.IDLE)
    val cameraState: StateFlow<CameraState> = _cameraState.asStateFlow()

    /** Real FPS of frames delivered by CameraX ImageAnalysis (EMA-smoothed). 0 = not running. */
    private val _fps = MutableStateFlow(0f)
    val fps: StateFlow<Float> = _fps.asStateFlow()

    /** Real vehicle count. Stays 0 until the tracker lands in Phase 05 — never faked. */
    private val _vehicleCount = MutableStateFlow(0)
    val vehicleCount: StateFlow<Int> = _vehicleCount.asStateFlow()

    private var lastFrameTimestampNs = 0L
    private var sessionStartMillis = 0L

    fun start() {
        sessionStartMillis = System.currentTimeMillis()
        lastFrameTimestampNs = 0L
        _fps.value = 0f
        _cameraState.value = CameraState.RUNNING
    }

    fun pause() {
        _cameraState.value = CameraState.PAUSED
    }

    fun resume() {
        lastFrameTimestampNs = 0L
        _cameraState.value = CameraState.RUNNING
    }

    /** Saves the session to Room (real) and releases the camera. */
    fun stop() {
        val started = sessionStartMillis
        viewModelScope.launch {
            if (started > 0L) {
                sessionRepository.insert(
                    SessionEntity(
                        startedAtMillis = started,
                        endedAtMillis = System.currentTimeMillis(),
                        vehicleCount = _vehicleCount.value,
                        source = "live"
                    )
                )
            }
            _cameraState.value = CameraState.IDLE
            _fps.value = 0f
            lastFrameTimestampNs = 0L
        }
    }

    /** Called per frame by the ImageAnalysis analyzer — timestamp math only, no inference. */
    fun onFrameAnalyzed(timestampNs: Long) {
        if (_cameraState.value != CameraState.RUNNING) return
        if (lastFrameTimestampNs != 0L) {
            val deltaNs = timestampNs - lastFrameTimestampNs
            if (deltaNs > 0) {
                val instantFps = 1_000_000_000f / deltaNs
                _fps.value = if (_fps.value == 0f) instantFps else _fps.value * 0.85f + instantFps * 0.15f
            }
        }
        lastFrameTimestampNs = timestampNs
    }
}

/**
 * Live Camera screen (Screen 2 of the brief) — the one screen that is fully
 * real in Phase 03: working CameraX preview, Start/Pause/Resume/Stop,
 * snapshot capture, and an FPS counter wired to real frame timestamps.
 * Overlay toggles are wired to Settings (they will draw detections once
 * Phase 04 lands); the vehicle counter stays 0 until tracking lands.
 */
@Composable
fun LiveCameraScreen(
    viewModel: LiveCameraViewModel,
    settingsRepository: SettingsRepository
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val cameraState by viewModel.cameraState.collectAsState()
    val fps by viewModel.fps.collectAsState()
    val vehicleCount by viewModel.vehicleCount.collectAsState()

    val overlayBoxes by settingsRepository.overlayBoxes.collectAsState(initial = true)
    val overlayMasks by settingsRepository.overlayMasks.collectAsState(initial = true)
    val overlayIds by settingsRepository.overlayIds.collectAsState(initial = true)
    val overlayPlates by settingsRepository.overlayPlates.collectAsState(initial = true)

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    val previewView = remember { PreviewView(context) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    var snapshotMessage by remember { mutableStateOf<String?>(null) }

    // (Re)bind CameraX whenever permission or run-state changes. The
    // try/finally unbinds on state change and on leaving the screen.
    LaunchedEffect(hasPermission, cameraState) {
        if (!hasPermission) return@LaunchedEffect
        val provider = withContext(Dispatchers.IO) {
            ProcessCameraProvider.getInstance(context).get()
        }
        try {
            bindCamera(provider, lifecycleOwner, previewView, imageCapture, cameraState, viewModel)
            kotlinx.coroutines.awaitCancellation()
        } finally {
            provider.unbindAll()
        }
    }

    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Camera permission needed", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "ROADLENS AI analyses the camera feed on-device only. " +
                    "The camera runs in the foreground, only after you press Start.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("Grant camera permission")
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            // Live stats overlay — real values only.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "FPS: ${if (fps > 0f) "%.1f".format(fps) else "—"}",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Vehicles: $vehicleCount",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    when (cameraState) {
                        CameraState.IDLE -> "Stopped"
                        CameraState.RUNNING -> "Running"
                        CameraState.PAUSED -> "Paused"
                    },
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (cameraState == CameraState.IDLE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Press Start to open the camera", color = Color.White)
                }
            }
        }

        snapshotMessage?.let { msg ->
            Text(msg, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
        }

        // Overlay toggles (Settings-backed). They control what will be drawn
        // once detection lands in Phase 04.
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Overlays (active once detection lands — Phase 04)", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OverlayToggle("Boxes", overlayBoxes) { scope.launch { settingsRepository.setOverlayBoxes(it) } }
                OverlayToggle("Masks", overlayMasks) { scope.launch { settingsRepository.setOverlayMasks(it) } }
                OverlayToggle("IDs", overlayIds) { scope.launch { settingsRepository.setOverlayIds(it) } }
                OverlayToggle("Plates", overlayPlates) { scope.launch { settingsRepository.setOverlayPlates(it) } }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (cameraState) {
                CameraState.IDLE -> {
                    Button(onClick = { viewModel.start() }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Start")
                        Text("Start")
                    }
                }
                CameraState.RUNNING -> {
                    Button(onClick = { viewModel.pause() }) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause")
                        Text("Pause")
                    }
                    Button(onClick = { viewModel.stop() }) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop")
                        Text("Stop")
                    }
                }
                CameraState.PAUSED -> {
                    Button(onClick = { viewModel.resume() }) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Resume")
                        Text("Resume")
                    }
                    Button(onClick = { viewModel.stop() }) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop")
                        Text("Stop")
                    }
                }
            }
            IconButton(
                enabled = cameraState != CameraState.IDLE,
                onClick = {
                    val file = File(context.cacheDir, "snapshot_${System.currentTimeMillis()}.jpg")
                    val options = ImageCapture.OutputFileOptions.Builder(file).build()
                    imageCapture.takePicture(
                        options,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                snapshotMessage = "Snapshot saved: ${file.name}"
                            }

                            override fun onError(exception: ImageCaptureException) {
                                snapshotMessage = "Snapshot failed: ${exception.message}"
                                Log.e("LiveCamera", "Snapshot failed", exception)
                            }
                        }
                    )
                }
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = "Capture snapshot")
            }
        }
    }
}

@Composable
private fun OverlayToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun bindCamera(
    provider: ProcessCameraProvider,
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    imageCapture: ImageCapture,
    state: CameraState,
    viewModel: LiveCameraViewModel
) {
    provider.unbindAll()
    val preview = Preview.Builder().build().also {
        it.setSurfaceProvider(previewView.surfaceProvider)
    }
    val selector = CameraSelector.DEFAULT_BACK_CAMERA
    when (state) {
        CameraState.RUNNING -> {
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(ContextCompat.getMainExecutor(previewView.context)) { image ->
                // Phase 03: timestamp math for the FPS meter only. No inference here.
                viewModel.onFrameAnalyzed(image.imageInfo.timestamp)
                image.close()
            }
            provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, imageCapture)
        }
        CameraState.PAUSED -> {
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
        }
        CameraState.IDLE -> {
            // Camera released.
        }
    }
}
