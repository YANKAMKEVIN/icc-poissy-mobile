package com.kevin.icc.ui.navette.passenger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.NavetteRepository
import com.kevin.icc.data.repository.PassengerFeed
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PassengerViewModel(private val navette: NavetteRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<PassengerFeed>>(UiState.Loading)
    val state: StateFlow<UiState<PassengerFeed>> = _state.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private var pollJob: Job? = null

    /** Called when the screen becomes visible; stopped again via [stopPolling]. */
    fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                load()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
    }

    fun refresh() {
        _refreshing.value = true
        viewModelScope.launch {
            load()
            _refreshing.value = false
        }
    }

    private suspend fun load() {
        try {
            val feed = navette.passengerFeed()
            _state.value = UiState.Content(feed)
        } catch (e: IccApiException) {
            // Keep showing existing content on a transient poll failure.
            if (_state.value !is UiState.Content) {
                _state.value = UiState.Error(e.error.userMessage())
            }
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 10_000L
    }
}
