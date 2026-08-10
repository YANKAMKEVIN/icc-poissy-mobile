package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.AttendanceStatsResponse
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StatsViewModel(private val attendance: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<AttendanceStatsResponse>>(UiState.Loading)
    val state: StateFlow<UiState<AttendanceStatsResponse>> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val stats = attendance.attendanceStats()
                _state.value = if (stats.isEmpty) UiState.Empty else UiState.Content(stats)
            } catch (e: IccApiException) {
                _state.value = UiState.Error(e.error.userMessage())
            }
        }
    }
}
