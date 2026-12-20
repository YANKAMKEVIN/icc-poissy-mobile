package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.Service
import com.kevin.icc.domain.model.WeekSummary
import com.kevin.icc.domain.model.computeWeekSummary
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WeekSummaryViewModel(
    private val services: List<Service>,
    private val attendance: AttendanceRepository
) : ViewModel() {

    // null while loading; the récap card hides until totals are available.
    private val _summary = MutableStateFlow<WeekSummary?>(null)
    val summary: StateFlow<WeekSummary?> = _summary.asStateFlow()

    // Per-culte present counts, so each service card can show its gauge.
    private val _counts = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val counts: StateFlow<Map<Int, Int>> = _counts.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init { refresh() }

    fun refresh() {
        _loading.value = true
        viewModelScope.launch {
            try {
                val counts = coroutineScope {
                    services.map { s ->
                        async { s.id to (s.count ?: runCatching { attendance.count(s.id) }.getOrDefault(0)) }
                    }.awaitAll().toMap()
                }
                _counts.value = counts
                _summary.value = computeWeekSummary(services, counts)
            } finally {
                _loading.value = false
            }
        }
    }
}
