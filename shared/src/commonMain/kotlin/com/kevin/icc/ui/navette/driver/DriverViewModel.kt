package com.kevin.icc.ui.navette.driver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.platform.LocationProvider
import com.kevin.icc.core.platform.openLocationSettings
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.NavetteRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ShuttleDirection
import com.kevin.icc.domain.model.ShuttlePhase
import com.kevin.icc.domain.model.ShuttleStatus
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import com.kevin.icc.core.platform.GpsFix
import com.kevin.icc.domain.model.haversineMeters
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DriverUiState(
    val active: Boolean = false,
    val stationId: Int = 1,
    val phase: ShuttlePhase = ShuttlePhase.Morning,
    val direction: ShuttleDirection = ShuttleDirection.ChurchToStation,
    val status: ShuttleStatus? = null,
    val needsPermission: Boolean = false,
    val locationDisabled: Boolean = false,
    /** Service started but no GPS position has reached the server yet. */
    val awaitingFirstFix: Boolean = false,
    /** No GPS fix arrived within the expected delay — the driver is likely invisible to passengers. */
    val noFixWarning: Boolean = false,
    val error: String? = null,
    val starting: Boolean = false
)

class DriverViewModel(
    private val navette: NavetteRepository,
    private val location: LocationProvider
) : ViewModel() {

    private val _state = MutableStateFlow(DriverUiState())
    val state: StateFlow<DriverUiState> = _state.asStateFlow()

    private var positionJob: Job? = null

    fun setStation(id: Int) = _state.update { it.copy(stationId = id) }
    fun setPhase(phase: ShuttlePhase) = _state.update { it.copy(phase = phase) }
    fun setDirection(direction: ShuttleDirection) = _state.update { it.copy(direction = direction) }

    fun openSettings() = openLocationSettings()

    /** Re-check permission/location when the screen becomes visible (e.g. back from settings). */
    fun onResume() {
        if (_state.value.active) return
        viewModelScope.launch {
            val granted = location.hasPermission()
            val enabled = location.isEnabled()
            _state.update {
                it.copy(
                    needsPermission = it.needsPermission && !granted,
                    locationDisabled = it.locationDisabled && !enabled
                )
            }
        }
    }

    fun startService() {
        if (_state.value.active || _state.value.starting) return
        _state.update { it.copy(starting = true, error = null) }
        viewModelScope.launch {
            if (!location.hasPermission() && !location.requestPermission()) {
                _state.update { it.copy(starting = false, needsPermission = true) }
                return@launch
            }
            if (!location.isEnabled()) {
                // Permission granted but device location is OFF — nothing would reach the server.
                _state.update { it.copy(starting = false, locationDisabled = true, needsPermission = false) }
                return@launch
            }
            _state.update {
                it.copy(
                    active = true,
                    starting = false,
                    needsPermission = false,
                    locationDisabled = false,
                    awaitingFirstFix = true,
                    noFixWarning = false
                )
            }
            // Keep the position loop alive when the app goes to the background.
            location.keepAliveInBackground(true)
            positionJob = viewModelScope.launch {
                // Warn the driver if no fix has been sent shortly after starting.
                val warnJob = launch {
                    delay(FIRST_FIX_TIMEOUT_MS)
                    if (_state.value.awaitingFirstFix) _state.update { it.copy(noFixWarning = true) }
                }
                // conflate: after a network stall, send the freshest fix rather than a burst of stale ones.
                var lastSent: GpsFix? = null
                var lastSentAt = TimeSource.Monotonic.markNow()
                location.positions(intervalMillis = 5_000).conflate().collect { fix ->
                    val s = _state.value
                    // Parked (moved < MIN_MOVE_METERS): only a heartbeat every PARKED_HEARTBEAT.
                    // The server marks a shuttle stale after 900 s without position, so this is
                    // far on the safe side while saving most POSTs (and battery) at the station.
                    val previous = lastSent
                    if (previous != null &&
                        haversineMeters(previous.lat, previous.lng, fix.lat, fix.lng) < MIN_MOVE_METERS &&
                        lastSentAt.elapsedNow() < PARKED_HEARTBEAT
                    ) return@collect
                    try {
                        val status = navette.sendPosition(
                            lat = fix.lat,
                            lng = fix.lng,
                            stationId = s.stationId,
                            phase = s.phase,
                            direction = s.direction
                        )
                        lastSent = fix
                        lastSentAt = TimeSource.Monotonic.markNow()
                        warnJob.cancel()
                        _state.update {
                            it.copy(
                                status = status,
                                awaitingFirstFix = false,
                                noFixWarning = false,
                                error = null
                            )
                        }
                    } catch (e: IccApiException) {
                        _state.update { it.copy(error = e.error.userMessage()) }
                    }
                }
            }
        }
    }

    fun stopService() {
        positionJob?.cancel()
        positionJob = null
        viewModelScope.launch {
            location.keepAliveInBackground(false)
            runCatching { navette.stop() }
                .onFailure { Napier.w("navette stop failed", it, tag = "Driver") }
            _state.update {
                it.copy(active = false, status = null, awaitingFirstFix = false, noFixWarning = false)
            }
        }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here, so stopService() would never send /stop:
        // end the shuttle from a scope that outlives this ViewModel.
        positionJob?.cancel()
        val wasActive = _state.value.active
        if (wasActive || navette.isDriving) {
            CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
                if (wasActive) location.keepAliveInBackground(false)
                runCatching { navette.stopIfDriving() }
                    .onFailure { Napier.w("navette stop on clear failed", it, tag = "Driver") }
            }
        }
        super.onCleared()
    }

    private companion object {
        const val FIRST_FIX_TIMEOUT_MS = 12_000L
        const val MIN_MOVE_METERS = 15.0
        val PARKED_HEARTBEAT = 30.seconds
    }
}
