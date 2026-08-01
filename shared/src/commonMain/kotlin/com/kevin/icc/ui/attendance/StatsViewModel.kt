package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.StatsData
import com.kevin.icc.domain.model.computeAttendanceStats
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StatsViewModel(private val attendance: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<StatsData>>(UiState.Loading)
    val state: StateFlow<UiState<StatsData>> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val services = attendance.services().services
                if (services.isEmpty()) {
                    _state.value = UiState.Empty
                    return@launch
                }
                // Fetch counts in parallel; a failed count degrades to 0 rather than failing all.
                val counts = coroutineScope {
                    services.map { service ->
                        async { service.id to runCatching { attendance.count(service.id) }.getOrDefault(0) }
                    }.awaitAll().toMap()
                }
                _state.value = UiState.Content(computeAttendanceStats(services, counts))
            } catch (e: IccApiException) {
                _state.value = UiState.Error(e.error.userMessage())
            }
        }
    }
}
