package com.kevin.icc.ui.navette.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.NavetteRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ShuttleStatus
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AdminShuttlesViewModel(private val navette: NavetteRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<List<ShuttleStatus>>>(UiState.Loading)
    val state: StateFlow<UiState<List<ShuttleStatus>>> = _state.asStateFlow()

    private var pollJob: Job? = null

    fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                load()
                delay(15_000)
            }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    fun refresh() { viewModelScope.launch { load() } }

    private suspend fun load() {
        try {
            val shuttles = navette.activeShuttles()
            _state.value = if (shuttles.isEmpty()) UiState.Empty else UiState.Content(shuttles)
        } catch (e: IccApiException) {
            if (_state.value !is UiState.Content) _state.value = UiState.Error(e.error.userMessage())
        }
    }
}
