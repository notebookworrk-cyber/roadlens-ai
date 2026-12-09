package com.roadlens.ai.feature.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.ui.components.EmptyState
import com.roadlens.ai.ui.components.RoadLensCard
import com.roadlens.ai.ui.components.RoadLensTopBar
import com.roadlens.ai.ui.components.ScreenBackground
import com.roadlens.ai.ui.components.StatusPill
import com.roadlens.ai.ui.rememberAppContainer
import com.roadlens.ai.ui.theme.RoadLensAccent
import com.roadlens.ai.ui.theme.RoadLensDanger
import com.roadlens.ai.ui.theme.RoadLensMuted
import com.roadlens.ai.util.formatTimestamp

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenSession: (String) -> Unit,
) {
    val context = LocalContext.current
    val container = rememberAppContainer()
    val viewModel: HistoryViewModel = viewModel { HistoryViewModel(container) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    var pendingExport by remember { mutableStateOf<AnalysisSession?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val session = pendingExport
        if (uri != null && session != null) {
            val json = viewModel.jsonFor(session.id).orEmpty()
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray())
            }
        }
        pendingExport = null
    }

    var pendingDelete by remember { mutableStateOf<AnalysisSession?>(null) }

    ScreenBackground {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            RoadLensTopBar(
                title = "Session History",
                subtitle = "${state.sessions.size} stored locally",
                onBack = onBack,
            )

            if (state.sessions.isEmpty()) {
                EmptyState(
                    title = if (state.loading) "Loading" else "No saved sessions",
                    message = "Completed camera and video analyses appear here. Sessions never leave this device unless you export them.",
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.sessions, key = { it.id }) { session ->
                        RoadLensCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSession(session.id) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    if (session.source == "camera") "Live camera" else "Video analysis",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                StatusPill("${session.vehicleCount} vehicles", RoadLensAccent)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                session.sourceName ?: formatTimestamp(session.createdAt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = RoadLensMuted,
                            )
                            Text(
                                "${session.framesProcessed} frames  |  ${session.averageInferenceMs} ms/frame avg  |  ${session.vehicles.count { it.plate != null }} plates",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoadLensMuted,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { onOpenSession(session.id) }) { Text("View") }
                                TextButton(
                                    onClick = {
                                        pendingExport = session
                                        exportLauncher.launch("roadlens-${session.id}.json")
                                    },
                                ) { Text("Export") }
                                TextButton(onClick = { pendingDelete = session }) {
                                    Text("Delete", color = RoadLensDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete session?") },
            text = { Text("This removes ${session.vehicleCount} vehicle records and their snapshots from this device. It cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(session.id)
                        pendingDelete = null
                    },
                ) { Text("Delete", color = RoadLensDanger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}
