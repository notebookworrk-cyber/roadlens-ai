package ai.roadlens.ui.settings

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ai.roadlens.data.session.SessionRepository
import ai.roadlens.data.settings.PerformanceMode
import ai.roadlens.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {
    val resolution: StateFlow<Int> = settingsRepository.inferenceResolution
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 416)
    val performanceMode: StateFlow<PerformanceMode> = settingsRepository.performanceMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PerformanceMode.BALANCED)
    val detectionThreshold: StateFlow<Float> = settingsRepository.detectionThreshold
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0.50f)
    val overlayBoxes: StateFlow<Boolean> = settingsRepository.overlayBoxes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val overlayMasks: StateFlow<Boolean> = settingsRepository.overlayMasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val overlayIds: StateFlow<Boolean> = settingsRepository.overlayIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val overlayPlates: StateFlow<Boolean> = settingsRepository.overlayPlates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val autoExpireDays: StateFlow<Int> = settingsRepository.autoExpireDays
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 30)

    fun setResolution(px: Int) = viewModelScope.launch { settingsRepository.setInferenceResolution(px) }
    fun setPerformanceMode(mode: PerformanceMode) = viewModelScope.launch { settingsRepository.setPerformanceMode(mode) }
    fun setDetectionThreshold(value: Float) = viewModelScope.launch { settingsRepository.setDetectionThreshold(value) }
    fun setOverlayBoxes(enabled: Boolean) = viewModelScope.launch { settingsRepository.setOverlayBoxes(enabled) }
    fun setOverlayMasks(enabled: Boolean) = viewModelScope.launch { settingsRepository.setOverlayMasks(enabled) }
    fun setOverlayIds(enabled: Boolean) = viewModelScope.launch { settingsRepository.setOverlayIds(enabled) }
    fun setOverlayPlates(enabled: Boolean) = viewModelScope.launch { settingsRepository.setOverlayPlates(enabled) }
    fun setAutoExpireDays(days: Int) = viewModelScope.launch { settingsRepository.setAutoExpireDays(days) }
    fun deleteAllSessions() = viewModelScope.launch { sessionRepository.deleteAll() }
}

/**
 * Settings (Screen 7 of the brief) — every control is backed by DataStore
 * and persists. Inference settings apply once the vision engine lands
 * (Phase 04); overlay and privacy controls work now.
 */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val resolution by viewModel.resolution.collectAsState()
    val performanceMode by viewModel.performanceMode.collectAsState()
    val threshold by viewModel.detectionThreshold.collectAsState()
    val overlayBoxes by viewModel.overlayBoxes.collectAsState()
    val overlayMasks by viewModel.overlayMasks.collectAsState()
    val overlayIds by viewModel.overlayIds.collectAsState()
    val overlayPlates by viewModel.overlayPlates.collectAsState()
    val autoExpireDays by viewModel.autoExpireDays.collectAsState()
    var deleteMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        // --- Inference ---
        Text("Inference", style = MaterialTheme.typography.titleMedium)
        Text("Input resolution (applies once detection lands — Phase 04)", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(320, 416, 640).forEach { px ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = resolution == px, onClick = { viewModel.setResolution(px) })
                    Text("$px px", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Performance mode (D13)", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PerformanceMode.entries.forEach { mode ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = performanceMode == mode, onClick = { viewModel.setPerformanceMode(mode) })
                    Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Detection sensitivity: ${"%.2f".format(threshold)}", style = MaterialTheme.typography.bodySmall)
        Slider(
            value = threshold,
            onValueChange = { viewModel.setDetectionThreshold(it) },
            valueRange = 0.25f..0.75f,
            steps = 9
        )

        // --- Overlays ---
        Text("Overlay preferences", style = MaterialTheme.typography.titleMedium)
        SettingSwitch("Bounding boxes", overlayBoxes, viewModel::setOverlayBoxes)
        SettingSwitch("Segmentation masks", overlayMasks, viewModel::setOverlayMasks)
        SettingSwitch("Tracking IDs", overlayIds, viewModel::setOverlayIds)
        SettingSwitch("Number plates", overlayPlates, viewModel::setOverlayPlates)

        // --- Privacy (D8) ---
        Text("Privacy", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                "On-device only: all inference runs locally on this phone. " +
                    "No frames, plate text or location ever leaves the device. " +
                    "Tracking IDs are session-scoped and discarded.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
        Text("Auto-delete sessions older than", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Never", 7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (days, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = autoExpireDays == days, onClick = { viewModel.setAutoExpireDays(days) })
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // --- Storage ---
        Text("Storage", style = MaterialTheme.typography.titleMedium)
        Button(onClick = {
            viewModel.deleteAllSessions()
            deleteMessage = "All sessions deleted."
        }) {
            Text("Delete all sessions")
        }
        deleteMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
