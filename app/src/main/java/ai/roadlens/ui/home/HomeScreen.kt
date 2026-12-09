package ai.roadlens.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.roadlens.data.model.ModelStatus
import ai.roadlens.data.model.ModelStatusProvider
import ai.roadlens.data.session.SessionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    sessionRepository: SessionRepository,
    modelStatusProvider: ModelStatusProvider
) : ViewModel() {
    /** Real counts from Room — 0 until the first Live session is stopped. */
    val sessionCount: StateFlow<Int> = sessionRepository.sessionCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val totalVehicles: StateFlow<Long> = sessionRepository.totalVehicles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    /** Real asset check — Missing until Phase 04 exports the model. */
    val vehicleModelStatus: ModelStatus = modelStatusProvider.vehicleModelStatus()
    val plateModelStatus: ModelStatus = modelStatusProvider.plateModelStatus()
}

/**
 * Home dashboard (Screen 1 of the brief). Every number comes from real
 * state (Room counts, asset checks). Nothing is fabricated: where the
 * vision engine is not built yet, the card says so.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenLive: () -> Unit,
    onOpenVideoLab: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val sessionCount by viewModel.sessionCount.collectAsState()
    val totalVehicles by viewModel.totalVehicles.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ROADLENS AI", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Point your camera at traffic. Detect, segment, track — on-device.",
            style = MaterialTheme.typography.bodyMedium
        )

        HomeCard(title = "Live Detection", body = "Real-time camera analysis with masks, tracking IDs and plates.", onClick = onOpenLive)
        HomeCard(title = "Analyse Video", body = "Import a video and run the same pipeline over it.", onClick = onOpenVideoLab)
        HomeCard(
            title = "Previous Sessions",
            body = "$sessionCount session(s) stored locally.",
            onClick = onOpenHistory
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard(title = "Vehicles analysed", value = totalVehicles.toString(), modifier = Modifier.weight(1f))
            StatCard(title = "Sessions", value = sessionCount.toString(), modifier = Modifier.weight(1f))
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Model status", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(modelLine("Vehicle detection + segmentation", viewModel.vehicleModelStatus))
                Text(modelLine("Number-plate detector", viewModel.plateModelStatus))
                Spacer(Modifier.height(8.dp))
                Text(
                    "Models are exported in Phase 04. Until then the Live screen shows the camera feed and a real FPS meter, but no detections.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Performance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    "No measurements yet. FPS and latency are measured live on the Live screen — never estimated here.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private fun modelLine(label: String, status: ModelStatus): String = when (status) {
    is ModelStatus.Missing -> "$label: not downloaded yet"
    is ModelStatus.Present -> "$label: ${status.fileName} (${status.sizeBytes / 1_024} KB)"
}

@Composable
private fun HomeCard(title: String, body: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(title, style = MaterialTheme.typography.bodySmall)
        }
    }
}
