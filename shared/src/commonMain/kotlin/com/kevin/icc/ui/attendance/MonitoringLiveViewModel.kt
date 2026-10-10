package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.domain.model.latestSundayCultes
import com.kevin.icc.ui.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Aggregated live view of the day's cultes (mirrors the admin "Monitoring live"). */
data class LiveDay(
    val dateLabel: String,
    val totalCumulative: Int,
    val recent: Int,
    val firstVisit: Int,
    val adults: Int,
    val children: Int,
    val cultes: List<Monitoring>
)

class MonitoringLiveViewModel(private val attendance: AttendanceRepository) : ViewModel() {

    private val _state = MutableStateFlow<UiState<LiveDay>>(UiState.Loading)
    val state: StateFlow<UiState<LiveDay>> = _state.asStateFlow()

    private var pollJob: kotlinx.coroutines.Job? = null

    // The day's cultes barely change: refetch the whole services list every few minutes only,
    // and poll just the per-culte monitoring.
    private var cultesCache: List<com.kevin.icc.domain.model.Service>? = null
    private var cultesFetchedAt = kotlin.time.TimeSource.Monotonic.markNow()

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
        pollJob?.cancel(); pollJob = null
    }

    fun refresh() { viewModelScope.launch { load() } }

    private suspend fun load() {
        try {
            val cultes = cultesCache?.takeIf { cultesFetchedAt.elapsedNow() < CULTES_TTL }
                ?: latestSundayCultes(attendance.services().services).also {
                    cultesCache = it
                    cultesFetchedAt = kotlin.time.TimeSource.Monotonic.markNow()
                }
            if (cultes.isEmpty()) { _state.value = UiState.Empty; return }
            val monitorings = coroutineScope {
                cultes.map { c -> async { runCatching { attendance.monitoring(c.id) }.getOrNull() } }
                    .awaitAll()
                    .filterNotNull()
            }
            val day = LiveDay(
                dateLabel = cultes.first().date,
                totalCumulative = monitorings.sumOf { it.total },
                recent = monitorings.sumOf { it.recent },
                firstVisit = monitorings.sumOf { it.firstVisit },
                adults = monitorings.sumOf { it.adults },
                children = monitorings.sumOf { it.children },
                cultes = monitorings
            )
            _state.value = UiState.Content(day)
        } catch (e: IccApiException) {
            if (_state.value !is UiState.Content) _state.value = UiState.Error(e.error.userMessage())
        }
    }

    private companion object {
        val CULTES_TTL = kotlin.time.Duration.parse("5m")
    }
}
