package com.roadlens.ai.feature.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.ui.components.RoadLensTopBar
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensDanger
import com.roadlens.ai.ui.theme.RoadLensGreen
import com.roadlens.ai.ui.theme.RoadLensMuted
import com.roadlens.ai.ui.theme.RoadLensSurface
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

@Composable
fun CameraScreen(
    onBack: () -> Unit,
    onSessionSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val container = rememberAppContainer()
    val viewModel: CameraViewModel = viewModel { CameraViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        try {
            val provider = context.awaitCameraProvider()
            cameraProvider = provider
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { image: ImageProxy -> viewModel.onFrame(image) }
            provider.unbindAll()
            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
        } catch (t: Throwable) {
            cameraError = t.message ?: "Camera could not be started"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraProvider?.unbindAll()
            executor.shutdown()
        }
    }

    LaunchedEffect(state.savedSessionId) {
        state.savedSessionId?.let(onSessionSaved)
    }

    androidx.activity.compose.BackHandler {
        viewModel.stop()
        onBack()
    }

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Live Detection",
                subtitle = state.modelStatus,
                onBack = { viewModel.stop(); onBack() },
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val frame: Bitmap? = state.frame
                if (frame != null) {
                    Image(
                        bitmap = frame.asImageBitmap(),
                        contentDescription = "Analysed camera frame",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (!hasPermission) "Camera permission required" else "Camera ready",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (!hasPermission) "Grant camera access to analyse a scene." else "Press Start to begin on-device analysis.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text("${"%.1f".format(state.fps)} FPS measured", style = MaterialTheme.typography.labelSmall, color = RoadLensGreen)
                    Text("${state.latencyMs} ms latency", style = MaterialTheme.typography.labelSmall, color = RoadLensAccent)
                    Text("${state.vehicleCount} vehicles", style = MaterialTheme.typography.labelSmall)
                    Text("${state.analyzedFrames} frames analysed", style = MaterialTheme.typography.labelSmall)
                }

                val error = state.error ?: cameraError
                if (error != null) {
                    Text(
                        error,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = RoadLensDanger,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverlayToggle("Masks", state.overlayOptions.showMasks) {
                    viewModel.updateOverlays { it.copy(showMasks = !it.showMasks) }
                }
                OverlayToggle("Boxes", state.overlayOptions.showBoxes) {
                    viewModel.updateOverlays { it.copy(showBoxes = !it.showBoxes) }
                }
                OverlayToggle("IDs", state.overlayOptions.showTrackIds) {
                    viewModel.updateOverlays { it.copy(showTrackIds = !it.showTrackIds) }
                }
                OverlayToggle("Plates", state.overlayOptions.showPlates) {
                    viewModel.updateOverlays { it.copy(showPlates = !it.showPlates) }
                }
                OverlayToggle("Trails", state.overlayOptions.showTrails) {
                    viewModel.updateOverlays { it.copy(showTrails = !it.showTrails) }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!state.running) {
                    Button(onClick = { viewModel.start() }, modifier = Modifier.weight(1f)) { Text("Start") }
                } else if (state.paused) {
                    Button(onClick = { viewModel.resume() }, modifier = Modifier.weight(1f)) { Text("Resume") }
                } else {
                    Button(onClick = { viewModel.pause() }, modifier = Modifier.weight(1f)) { Text("Pause") }
                }
                OutlinedButton(onClick = { viewModel.stop() }, enabled = state.running, modifier = Modifier.weight(1f)) {
                    Text("Stop")
                }
                OutlinedButton(onClick = { viewModel.captureSnapshot() }, enabled = state.frame != null) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "Capture snapshot")
                }
            }

            if (state.snapshotPath != null) {
                Text(
                    "Snapshot saved to app storage",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensMuted,
                )
            }
        }
    }
}

@Composable
private fun OverlayToggle(label: String, checked: Boolean, onClick: () -> Unit) {
    val color = if (checked) RoadLensAccent else RoadLensMuted
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (checked) RoadLensAccent.copy(alpha = 0.15f) else RoadLensSurface)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .clickableNoRipple(onClick),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

private suspend fun Context.awaitCameraProvider(): ProcessCameraProvider =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener(
            {
                try {
                    if (continuation.isActive) continuation.resume(future.get())
                } catch (t: Throwable) {
                    if (continuation.isActive) continuation.resumeWithException(t)
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }
