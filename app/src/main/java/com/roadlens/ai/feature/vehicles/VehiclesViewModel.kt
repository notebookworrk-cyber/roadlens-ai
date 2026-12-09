package com.roadlens.ai.feature.vehicles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VehiclesUiState(
    val session: AnalysisSession? = null,
    val loading: Boolean = true,
)

class VehiclesViewModel(
    private val container: AppContainer,
    private val sessionId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(VehiclesUiState())
    val state: StateFlow<VehiclesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.sessionRepository.load()
            container.sessionRepository.sessions.collect { sessions ->
                _state.update {
                    it.copy(
                        session = sessions.firstOrNull { session -> session.id == sessionId },
                        loading = false,
                    )
                }
            }
        }
    }
}
