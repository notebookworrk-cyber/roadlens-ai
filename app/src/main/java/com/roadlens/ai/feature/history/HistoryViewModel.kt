package com.roadlens.ai.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.roadlens.ai.data.model.AnalysisSession
import com.roadlens.ai.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val sessions: List<AnalysisSession> = emptyList(),
    val loading: Boolean = true,
)

class HistoryViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState())
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            container.sessionRepository.load()
            container.sessionRepository.sessions.collect { sessions ->
                _state.update { it.copy(sessions = sessions, loading = false) }
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch { container.sessionRepository.delete(id) }
    }

    fun jsonFor(id: String): String? =
        container.sessionRepository.session(id)?.let { container.sessionRepository.encode(it) }
}
