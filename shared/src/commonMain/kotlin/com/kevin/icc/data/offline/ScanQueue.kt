package com.kevin.icc.data.offline

import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.core.settings.AppSettings
import io.github.aakira.napier.Napier
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A scan that failed to reach the server and is awaiting replay. [id] keeps identical badges distinct. */
@Serializable
data class PendingScan(val token: String, val serviceId: Int, val id: Long = 0)

/** Outcome of [ScanQueue.submit]. */
enum class SubmitOutcome {
    /** Recorded by the server. */
    Sent,
    /** Server unreachable: kept locally and replayed when the connection returns. */
    Queued
}

/**
 * Buffers badge scans that fail on a flaky network and replays them when connectivity returns,
 * so a check-in is never silently lost at the door.
 */
class ScanQueue(
    private val attendance: AttendanceRepository,
    private val connectivity: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    // Persists the queue across process death (null in tests = memory only).
    private val settings: AppSettings? = null
) {
    private val mutex = Mutex()
    // Serializes replays: the connectivity trigger and the "retry" button must not double-POST.
    private val replayMutex = Mutex()
    private var nextId = 0L
    private val _pending = MutableStateFlow<List<PendingScan>>(emptyList())
    val pending: StateFlow<List<PendingScan>> = _pending.asStateFlow()

    init {
        restore()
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
     * Tries a scan immediately; when the server can't take it now (network, 5xx, maintenance,
     * session expired) it is queued for later. Definitive application errors (4xx) are surfaced
     * to the caller and never queued.
     */
    suspend fun submit(token: String, serviceId: Int): Result<SubmitOutcome> =
        try {
            attendance.scan(token, serviceId)
            Result.success(SubmitOutcome.Sent)
        } catch (e: IccApiException) {
            if (e.error.isRetryable()) {
                enqueue(token, serviceId)
                Result.success(SubmitOutcome.Queued)
            } else {
                Result.failure(e)
            }
        }

    private suspend fun enqueue(token: String, serviceId: Int) = mutex.withLock {
        _pending.update { it + PendingScan(token, serviceId, nextId++) }
        persist()
    }

    private fun restore() {
        val saved = settings?.loadPendingScans() ?: return
        val scans = runCatching {
            Json.decodeFromString(ListSerializer(PendingScan.serializer()), saved)
        }.getOrElse {
            Napier.w("Unreadable persisted scan queue, discarding", it, tag = "ScanQueue")
            emptyList()
        }
        _pending.value = scans
        nextId = (scans.maxOfOrNull { it.id } ?: -1) + 1
    }

    /** Called with [mutex] held, after every change. */
    private fun persist() {
        val scans = _pending.value
        settings?.savePendingScans(
            if (scans.isEmpty()) null else Json.encodeToString(ListSerializer(PendingScan.serializer()), scans)
        )
    }

    /** Replay all buffered scans; drop the ones that succeed or get a definitive 4xx. */
    suspend fun replay() = replayMutex.withLock {
        val snapshot = mutex.withLock { _pending.value }
        val done = mutableSetOf<PendingScan>()
        for (scan in snapshot) {
            try {
                attendance.scan(scan.token, scan.serviceId)
                done += scan
            } catch (e: IccApiException) {
                if (e.error.isRetryable()) {
                    // Still can't reach the server: keep it (and the rest) for the next round.
                    break
                }
                Napier.w("Dropping unreplayable scan: ${e.error.message}", tag = "ScanQueue")
                done += scan
            }
        }
        // Remove only what was handled: scans enqueued during the replay are kept.
        mutex.withLock {
            _pending.update { current -> current.filterNot { it in done } }
            persist()
        }
    }

    /** Forget pending scans (logout: they must not be replayed with the next user's token). */
    suspend fun clear() = mutex.withLock {
        _pending.value = emptyList()
        persist()
    }

    /** Failures where the scan may still succeed later. */
    private fun ApiError.isRetryable() = kind == ApiError.Kind.Network ||
        kind == ApiError.Kind.Server || kind == ApiError.Kind.Unauthorized
}
