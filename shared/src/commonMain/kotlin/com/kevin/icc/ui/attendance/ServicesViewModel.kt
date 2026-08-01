package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ServicesViewModel(private val attendance: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<AttendanceRepository.Services>>(UiState.Loading)
    val state: StateFlow<UiState<AttendanceRepository.Services>> = _state.asStateFlow()

    init { load() }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val services = attendance.services()
                _state.value = if (services.services.isEmpty()) UiState.Empty else UiState.Content(services)
            } catch (e: IccApiException) {
                _state.value = UiState.Error(e.error.userMessage())
            }
        }
    }
}
