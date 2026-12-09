package com.roadlens.ai.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.data.PerformanceMode
import com.roadlens.ai.data.RoadLensSettings
import com.roadlens.ai.ui.components.RoadLensCard
import com.roadlens.ai.ui.components.RoadLensTopBar
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensDanger
import com.roadlens.ai.ui.theme.RoadLensMuted
import com.roadlens.ai.ui.theme.RoadLensSurface
import com.roadlens.ai.util.formatPercent

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val container = rememberAppContainer()
    val viewModel: SettingsViewModel = viewModel { SettingsViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    ScreenBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Settings",
                subtitle = "Processing, overlays and privacy",
                onBack = onBack,
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Processing mode", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Controls camera processing width and how densely video frames are sampled. Slower modes trade speed for detail.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PerformanceMode.entries.forEach { mode ->
                                ModeOption(
                                    mode = mode,
                                    selected = state.settings.performanceMode == mode,
                                    onClick = { viewModel.setMode(mode) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Detection sensitivity: ${formatPercent(state.settings.detectionSensitivity)}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Slider(
                            value = state.settings.detectionSensitivity,
                            onValueChange = viewModel::setSensitivity,
                            valueRange = 0.1f..0.9f,
                        )
                        Text(
                            "Lower values keep more weak detections; higher values keep only confident ones.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoadLensMuted,
                        )
                    }
                }

                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Overlay preferences", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        SettingSwitch("Segmentation masks", "Per-instance mask overlay", state.settings.showMasks, { viewModel.toggleMasks() })
                        SettingSwitch("Bounding boxes", "Vehicle rectangles", state.settings.showBoxes, { viewModel.toggleBoxes() })
                        SettingSwitch("Tracking IDs", "Session-specific vehicle IDs", state.settings.showTrackIds, { viewModel.toggleIds() })
                        SettingSwitch("Plate overlays", "Validated plate text on frame", state.settings.showPlates, { viewModel.togglePlates() })
                        SettingSwitch("Tracking trails", "Recent centre-point path", state.settings.showTrails, { viewModel.toggleTrails() })
                    }
                }

                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Storage", style = MaterialTheme.typography.titleMedium)
                            Text(state.storageLabel, style = MaterialTheme.typography.labelLarge, color = RoadLensAccent)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Sessions and snapshots are stored in app-internal storage. Deleting them is permanent.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoadLensMuted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { viewModel.refreshStorage() }) { Text("Refresh") }
                            Button(
                                onClick = { confirmDeleteAll = true },
                                enabled = !state.deleting,
                            ) { Text(if (state.deleting) "Deleting..." else "Delete all sessions") }
                        }
                    }
                }

                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Privacy", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        PrivacyLine("All inference runs on this device. The app declares no network permission.")
                        PrivacyLine("Camera runs only while the live screen is open and the user has started it. No background capture.")
                        PrivacyLine("Plate text is validated for format only. It is never linked to an owner, address or identity.")
                        PrivacyLine("Sessions are temporary analysis records with explicit delete controls, not movement profiles.")
                    }
                }

                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("Model", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(state.modelStatus, style = MaterialTheme.typography.bodyMedium, color = RoadLensMuted)
                    }
                }

                item {
                    RoadLensCard(Modifier.fillMaxWidth()) {
                        Text("About", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("RoadLens AI 0.1.0 - on-device vehicle intelligence", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Built with Kotlin, Jetpack Compose, CameraX, LiteRT, OpenCV and ML Kit. See docs/ATTRIBUTION.md.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RoadLensMuted,
                        )
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all sessions?") },
            text = { Text("Every stored session and snapshot will be removed from this device. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllSessions()
                        confirmDeleteAll = false
                    },
                ) { Text("Delete everything", color = RoadLensDanger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ModeOption(
    mode: PerformanceMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) RoadLensAccent.copy(alpha = 0.16f) else RoadLensSurface)
            .border(
                1.dp,
                if (selected) RoadLensAccent else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(14.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Text(
            mode.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) RoadLensAccent else MaterialTheme.colorScheme.onSurface,
        )
        Text("${mode.processingWidth}px", style = MaterialTheme.typography.labelSmall, color = RoadLensMuted)
        Text("${mode.videoSampleIntervalMs} ms", style = MaterialTheme.typography.labelSmall, color = RoadLensMuted)
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RoadLensMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PrivacyLine(text: String) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text("•  ", color = RoadLensAccent)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
