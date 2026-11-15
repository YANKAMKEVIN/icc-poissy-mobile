package com.kevin.icc.data.offline

import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A scan that failed to reach the server and is awaiting replay. */
data class PendingScan(val token: String, val serviceId: Int)

/**
 * Buffers badge scans that fail on a flaky network and replays them when connectivity returns,
 * so a check-in is never silently lost at the door.
 */
class ScanQueue(
    private val attendance: AttendanceRepository,
    private val connectivity: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val mutex = Mutex()
    private val _pending = MutableStateFlow<List<PendingScan>>(emptyList())
    val pending: StateFlow<List<PendingScan>> = _pending.asStateFlow()

    /** Network state as the queue sees it: offline scans are kept and replayed when it turns true. */
    val isOnline: StateFlow<Boolean> = connectivity.isConnected

    init {
        // Automatic replay when connection is restored
        scope.launch {
            connectivity.isConnected
                .filter { it } // Only when becoming true
                .collect {
                    if (_pending.value.isNotEmpty()) {
                        Napier.i("Connection restored, replaying scans...", tag = "ScanQueue")
                        replay()
                    }
                }
        }
    }

    /**
     * Tries a scan immediately; on a *network* failure it is queued for later.
     * Application errors (4xx) are surfaced to the caller and never queued.
     */
    suspend fun submit(token: String, serviceId: Int): Result<Unit> =
        try {
            attendance.scan(token, serviceId)
            Result.success(Unit)
        } catch (e: IccApiException) {
            if (e.error.kind == ApiError.Kind.Network) {
                enqueue(PendingScan(token, serviceId))
                Result.success(Unit)
            } else {
                Result.failure(e)
            }
        }

    private suspend fun enqueue(scan: PendingScan) = mutex.withLock {
        _pending.value = _pending.value + scan
    }

    /** Replay all buffered scans; drop the ones that succeed or get a definitive 4xx. */
    suspend fun replay() {
        val snapshot = mutex.withLock { _pending.value }
        val survivors = mutableListOf<PendingScan>()
        for (scan in snapshot) {
            try {
                attendance.scan(scan.token, scan.serviceId)
            } catch (e: IccApiException) {
                if (e.error.kind == ApiError.Kind.Network) {
                    survivors += scan // still offline, keep for next round
                } else {
                    Napier.w("Dropping unreplayable scan: ${e.error.message}", tag = "ScanQueue")
                }
            }
        }
        mutex.withLock { _pending.value = survivors }
    }
}
