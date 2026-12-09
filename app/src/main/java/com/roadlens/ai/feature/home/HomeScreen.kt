package com.roadlens.ai.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.ui.components.RoadLensCard
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.components.StatTile
import com.roadlens.ai.ui.components.StatusPill
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensAmber
import com.roadlens.ai.ui.theme.RoadLensGreen
import com.roadlens.ai.ui.theme.RoadLensMuted
import com.roadlens.ai.ui.theme.RoadLensSurface
import com.roadlens.ai.util.formatTimestamp

@Composable
fun HomeScreen(
    onLiveDetection: () -> Unit,
    onAnalyseVideo: () -> Unit,
    onSessions: () -> Unit,
    onSettings: () -> Unit,
    onOpenSession: (String) -> Unit,
) {
    val container = rememberAppContainer()
    val viewModel: HomeViewModel = viewModel { HomeViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    ScreenBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            "ROADLENS AI",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Vehicle intelligence, on device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                    }
                    StatusPill(
                        text = if (state.modelReady) "Model ready" else "Model missing",
                        color = if (state.modelReady) RoadLensGreen else RoadLensAmber,
                    )
                }
            }

            item {
                Text(
                    state.modelStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensMuted,
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Vehicles", state.stats.vehicleCount.toString(), Modifier.weight(1f))
                    StatTile("Sessions", state.stats.sessionCount.toString(), Modifier.weight(1f))
                    StatTile("Plates", state.stats.platesRead.toString(), Modifier.weight(1f))
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionCard(
                        title = "Live Detection",
                        subtitle = "Camera scene analysis",
                        icon = Icons.Filled.Videocam,
                        accent = RoadLensAccent,
                        onClick = onLiveDetection,
                        modifier = Modifier.weight(1f),
                    )
                    ActionCard(
                        title = "Analyse Video",
                        subtitle = "Import and process",
                        icon = Icons.Filled.VideoLibrary,
                        accent = RoadLensGreen,
                        onClick = onAnalyseVideo,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionCard(
                        title = "Sessions",
                        subtitle = "History and exports",
                        icon = Icons.Filled.History,
                        accent = RoadLensAmber,
                        onClick = onSessions,
                        modifier = Modifier.weight(1f),
                    )
                    ActionCard(
                        title = "Settings",
                        subtitle = "Modes, overlays, privacy",
                        icon = Icons.Filled.Settings,
                        accent = RoadLensMuted,
                        onClick = onSettings,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                Text(
                    "LAST ANALYSIS",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensMuted,
                )
            }

            item {
                val last = state.lastSession
                if (last == null) {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("No sessions yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Run live detection or analyse a video to build your first session.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                    }
                } else {
                    LastSessionCard(last = last, onClick = { onOpenSession(last.id) })
                }
            }

            item {
                Text(
                    "Performance mode: ${state.performanceMode}. Inference speed is measured on device, never estimated.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RoadLensMuted,
                )
            }
        }
    }
}

@Composable
private fun LastSessionCard(last: AnalysisSession, onClick: () -> Unit) {
    RoadLensCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (last.source == "camera") "Live camera session" else "Video: ${last.sourceName ?: "imported file"}",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "${last.vehicleCount} vehicles",
                style = MaterialTheme.typography.labelLarge,
                color = RoadLensAccent,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "${formatTimestamp(last.createdAt)}  |  ${last.framesProcessed} frames  |  ${last.averageInferenceMs} ms/frame avg",
            style = MaterialTheme.typography.bodyMedium,
            color = RoadLensMuted,
        )
    }
}

@Composable
private fun ActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(RoadLensSurface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent)
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = RoadLensMuted)
    }
}
