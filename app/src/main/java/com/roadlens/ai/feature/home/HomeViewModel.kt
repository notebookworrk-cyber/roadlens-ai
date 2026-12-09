package com.roadlens.ai.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.data.model.LibraryStats
import com.roadlens.ai.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val stats: LibraryStats = LibraryStats(),
    val lastSession: AnalysisSession? = null,
    val modelStatus: String = "",
    val modelReady: Boolean = false,
    val performanceMode: String = "Balanced",
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(
        HomeUiState(
            modelStatus = container.modelStatus(),
            modelReady = container.segmenter.isReady,
        ),
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.sessionRepository.load()
            container.sessionRepository.sessions.collect { sessions ->
                _state.update {
                    it.copy(
                        stats = LibraryStats(
                            sessionCount = sessions.size,
                            vehicleCount = sessions.sumOf { session -> session.vehicleCount },
                            platesRead = sessions.sumOf { session ->
                                session.vehicles.count { vehicle -> vehicle.plate != null }
                            },
                        ),
                        lastSession = sessions.firstOrNull(),
                    )
                }
            }
        }
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings ->
                _state.update { it.copy(performanceMode = settings.performanceMode.label) }
            }
        }
    }
}
