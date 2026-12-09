package com.roadlens.ai.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roadlens.ai.data.PerformanceMode
import com.roadlens.ai.data.RoadLensSettings
import com.roadlens.ai.di.AppContainer
import com.roadlens.ai.util.formatBytes
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: RoadLensSettings = RoadLensSettings(),
    val modelStatus: String = "",
    val storageLabel: String = "Calculating...",
    val deleting: Boolean = false,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(
        SettingsUiState(modelStatus = container.modelStatus()),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings ->
                _state.update { it.copy(settings = settings) }
            }
        }
        refreshStorage()
    }

    fun setMode(mode: PerformanceMode) = update { it.copy(performanceMode = mode) }

    fun setSensitivity(value: Float) = update { it.copy(detectionSensitivity = value) }

    fun toggleMasks() = update { it.copy(showMasks = !it.showMasks) }
    fun toggleBoxes() = update { it.copy(showBoxes = !it.showBoxes) }
    fun toggleIds() = update { it.copy(showTrackIds = !it.showTrackIds) }
    fun togglePlates() = update { it.copy(showPlates = !it.showPlates) }
    fun toggleTrails() = update { it.copy(showTrails = !it.showTrails) }

    fun refreshStorage() {
        viewModelScope.launch {
            val bytes = container.sessionRepository.storageBytes()
            _state.update { it.copy(storageLabel = formatBytes(bytes)) }
        }
    }

    fun deleteAllSessions() {
        viewModelScope.launch {
            _state.update { it.copy(deleting = true) }
            container.sessionRepository.load()
            container.sessionRepository.sessions.value.map { it.id }.forEach { id ->
                container.sessionRepository.delete(id)
            }
            _state.update { it.copy(deleting = false) }
            refreshStorage()
        }
    }

    private fun update(transform: (RoadLensSettings) -> RoadLensSettings) {
        viewModelScope.launch { container.settingsRepository.update(transform) }
    }
}
