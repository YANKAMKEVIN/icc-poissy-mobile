package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ArrivalBucket
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface TimelineState {
    data object Loading : TimelineState
    /** The server timeline endpoint isn't available yet. */
    data object Unavailable : TimelineState
    data class Ready(val buckets: List<ArrivalBucket>) : TimelineState
}

class MonitoringViewModel(
    private val serviceId: Int,
    private val attendance: AttendanceRepository
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<Monitoring>>(UiState.Loading)
    val state: StateFlow<UiState<Monitoring>> = _state.asStateFlow()

    private val _timeline = MutableStateFlow<TimelineState>(TimelineState.Loading)
    val timeline: StateFlow<TimelineState> = _timeline.asStateFlow()

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private var pollJob: Job? = null

    fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive) {
                load()
                delay(20_000)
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
            _state.value = UiState.Content(attendance.monitoring(serviceId))
        } catch (e: IccApiException) {
            if (_state.value !is UiState.Content) _state.value = UiState.Error(e.error.userMessage())
        }
        // Best-effort: the timeline endpoint may not exist yet.
        val buckets = attendance.timeline(serviceId)
        _timeline.value = if (buckets == null) TimelineState.Unavailable else TimelineState.Ready(buckets)
    }
}
