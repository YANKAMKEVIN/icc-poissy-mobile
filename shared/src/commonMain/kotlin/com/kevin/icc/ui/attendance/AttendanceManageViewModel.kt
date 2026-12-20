package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.AttendanceEntry
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Who is present at a service, with the cancel action for managers (DELETE /attendance/{id}). */
class AttendanceManageViewModel(
    private val serviceId: Int,
    private val attendance: AttendanceRepository
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<List<AttendanceEntry>>>(UiState.Loading)
    val state: StateFlow<UiState<List<AttendanceEntry>>> = _state.asStateFlow()

    /** Id of the row being cancelled, so its button can show progress. */
    private val _busyId = MutableStateFlow<Int?>(null)
    val busyId: StateFlow<Int?> = _busyId.asStateFlow()

    /** Message of the last failed cancel, shown once and cleared by [dismissError]. */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init { load() }

    fun load() {
        viewModelScope.launch {
            try {
                val entries = attendance.attendanceList(serviceId)
                _state.value = if (entries.isEmpty()) UiState.Empty else UiState.Content(entries)
            } catch (e: IccApiException) {
                _state.value = UiState.Error(e.error.userMessage())
            }
        }
    }

    /** Cancels one attendance. The list is reloaded from the server so it matches what was deleted. */
    fun cancel(entry: AttendanceEntry) {
        if (_busyId.value != null) return
        viewModelScope.launch {
            _busyId.value = entry.id
            try {
                attendance.deleteAttendance(entry.id)
                refreshAfterChange()
            } catch (e: IccApiException) {
                _error.value = e.error.userMessage()
            } finally {
                _busyId.value = null
            }
        }
    }

    fun dismissError() { _error.value = null }

    private suspend fun refreshAfterChange() {
        try {
            val entries = attendance.attendanceList(serviceId)
            _state.value = if (entries.isEmpty()) UiState.Empty else UiState.Content(entries)
        } catch (e: IccApiException) {
            _error.value = e.error.userMessage()
        }
    }
}
