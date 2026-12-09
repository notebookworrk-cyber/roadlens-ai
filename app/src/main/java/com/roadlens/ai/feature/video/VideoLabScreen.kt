package com.roadlens.ai.feature.video

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.ui.components.RoadLensCard
import com.roadlens.ai.ui.components.RoadLensTopBar
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensDanger
import com.roadlens.ai.ui.theme.RoadLensGreen
import com.roadlens.ai.ui.theme.RoadLensMuted

@Composable
fun VideoLabScreen(
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
) {
    val context = LocalContext.current
    val container = rememberAppContainer()
    val viewModel: VideoLabViewModel = viewModel { VideoLabViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.chooseVideo(context, uri)
    }

    androidx.activity.compose.BackHandler {
        viewModel.cancel()
        onBack()
    }

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Video Laboratory",
                subtitle = "Import, process and inspect footage",
                onBack = {
                    viewModel.cancel()
                    onBack()
                },
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RoadLensCard(Modifier.fillMaxWidth()) {
                    Text(
                        state.videoName ?: "No video selected",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "MP4, WebM and other Android-supported containers. Frames are sampled at 2 fps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = RoadLensMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { picker.launch(arrayOf("video/*")) }) {
                            Text("Choose video")
                        }
                        Button(
                            onClick = { viewModel.process(context) },
                            enabled = state.videoName != null && !state.processing,
                        ) {
                            Text("Process")
                        }
                        if (state.processing) {
                            OutlinedButton(onClick = { viewModel.cancel() }) { Text("Cancel") }
                        }
                    }
                }

                if (state.processing || state.progress > 0f) {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Processing progress", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${(state.progress * 100).toInt()}%  |  ${state.framesProcessed} frames  |  ${state.vehiclesDetected} vehicles  |  ${state.latencyMs} ms last frame",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                    }
                }

                val preview: Bitmap? = state.preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (preview != null) {
                        Image(
                            bitmap = preview.asImageBitmap(),
                            contentDescription = "Annotated video frame",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text("Annotated preview appears here", style = MaterialTheme.typography.bodyMedium, color = RoadLensMuted)
                    }
                }

                if (state.summary.isNotEmpty()) {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Analysis summary", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        state.summary.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodyMedium, color = RoadLensGreen)
                        }
                        if (state.savedSessionId != null) {
                            Spacer(Modifier.height(10.dp))
                            Button(onClick = { onOpenSession(state.savedSessionId!!) }) {
                                Text("Open vehicle explorer")
                            }
                        }
                    }
                }

                state.error?.let { error ->
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = RoadLensDanger)
                }

                Text(
                    "The annotated MP4 export is not implemented in this build. Session data exports as JSON from history.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensAccent,
                )
            }
        }
    }
}
