package com.kevin.icc.data.offline

import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.settings.AppSettings
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import io.github.aakira.napier.Napier
import com.kevin.icc.core.util.currentTimeLabel
import com.kevin.icc.core.util.isoNowSeconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** What happened to a submitted scan: answered by the server, or kept for a later replay. */
sealed interface ScanOutcome {
    data class Sent(val result: ScanResult) : ScanOutcome
    data object Queued : ScanOutcome
}

/** A scan that failed to reach the server and is awaiting replay. */
/** [scannedAt] is the real time of the scan, kept so a replay reports it, not the replay time. */
@Serializable
data class PendingScan(val token: String, val serviceId: Int, val scannedAt: String? = null)

/** Keeps the queue across app restarts, so a scan made offline is not lost if the app is killed. */
interface PendingScanStore {
    fun load(): List<PendingScan>
    fun save(scans: List<PendingScan>)

    /** Memory only (tests, previews). */
    object None : PendingScanStore {
        override fun load(): List<PendingScan> = emptyList()
        override fun save(scans: List<PendingScan>) = Unit
    }
}

/** [PendingScanStore] as JSON in the app settings; unreadable content is treated as an empty queue. */
class SettingsPendingScanStore(private val settings: AppSettings) : PendingScanStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(PendingScan.serializer())

    override fun load(): List<PendingScan> {
        val raw = settings.pendingScans() ?: return emptyList()
        return try {
            json.decodeFromString(serializer, raw)
        } catch (e: SerializationException) {
            Napier.w("Unreadable pending scans dropped", e, tag = "ScanQueue")
            emptyList()
        } catch (e: IllegalArgumentException) {
            Napier.w("Unreadable pending scans dropped", e, tag = "ScanQueue")
            emptyList()
        }
    }

    override fun save(scans: List<PendingScan>) {
        settings.setPendingScans(if (scans.isEmpty()) null else json.encodeToString(serializer, scans))
    }
}

/**
 * Buffers badge scans that fail on a flaky network and replays them when connectivity returns,
 * so a check-in is never silently lost at the door.
 */
class ScanQueue(
    private val attendance: AttendanceRepository,
    private val connectivity: ConnectivityObserver,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** Where the queue survives an app restart; memory only by default. */
    private val store: PendingScanStore = PendingScanStore.None,
    /** Wall-clock "HH:mm" of a send attempt; injectable for tests. */
    private val clock: () -> String = ::currentTimeLabel,
    /** ISO 8601 instant stamped on each scan; injectable for tests. */
    private val now: () -> String = ::isoNowSeconds
) {
    private val mutex = Mutex()
    /** Serialises replays (auto replay on reconnect vs. a manual one) so no scan is sent twice. */
    private val replayMutex = Mutex()
    // Scans left by a previous run are replayed as soon as the network is there (see init).
    private val _pending = MutableStateFlow(store.load())
    val pending: StateFlow<List<PendingScan>> = _pending.asStateFlow()

    /** Network state as the queue sees it: offline scans are kept and replayed when it turns true. */
    val isOnline: StateFlow<Boolean> = connectivity.isConnected

    private val _replaying = MutableStateFlow(false)
    /** True while queued scans are being sent. */
    val replaying: StateFlow<Boolean> = _replaying.asStateFlow()

    private val _lastAttempt = MutableStateFlow<String?>(null)
    /** "HH:mm" of the last attempt to send the queued scans, null before the first one. */
    val lastAttempt: StateFlow<String?> = _lastAttempt.asStateFlow()

    private val _rejected = MutableSharedFlow<PendingScan>(extraBufferCapacity = 64)
    /**
     * Queued scans the server refused for good when they were replayed (unknown badge, closed
     * service…), a 409 "already present" aside. They leave the queue like sent ones, so this is
     * the only way to tell them apart.
     */
    val rejected: SharedFlow<PendingScan> = _rejected.asSharedFlow()

    private val _alreadyPresent = MutableSharedFlow<PendingScan>(extraBufferCapacity = 64)
    /**
     * Queued scans the server answered "already present" when they were replayed (a 409, or an
     * "already" status): the person is checked in, but not by this scan.
     */
    val alreadyPresent: SharedFlow<PendingScan> = _alreadyPresent.asSharedFlow()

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
     * The outcome tells a scan the server answered (possibly "already present") from a queued one.
     */
    suspend fun submit(token: String, serviceId: Int): Result<ScanOutcome> {
        val at = now()
        return try {
            Result.success(ScanOutcome.Sent(attendance.scan(token, serviceId, at)))
        } catch (e: IccApiException) {
            if (e.error.kind == ApiError.Kind.Network) {
                enqueue(PendingScan(token, serviceId, at))
                Result.success(ScanOutcome.Queued)
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun enqueue(scan: PendingScan) = mutex.withLock {
        _pending.value = _pending.value + scan
        store.save(_pending.value)
    }

    /**
     * Replay all buffered scans; drop the ones that succeed or get a definitive 4xx.
     *
     * Only the scans actually handled are removed: anything enqueued while the replay runs stays
     * in the queue. A 401 is not definitive (the session expired, the scan itself is fine), so the
     * scan is kept and the replay stops until the user is signed in again.
     */
    suspend fun replay() = replayMutex.withLock {
        _replaying.value = true
        _lastAttempt.value = clock()
        try {
            replayPending()
        } finally {
            _replaying.value = false
        }
    }

    private suspend fun replayPending() {
        val snapshot = mutex.withLock { _pending.value }
        val handled = mutableListOf<PendingScan>()
        for (scan in snapshot) {
            try {
                val result = attendance.scan(scan.token, scan.serviceId, scan.scannedAt ?: now())
                handled += scan
                if (result.alreadyPresent) _alreadyPresent.tryEmit(scan)
            } catch (e: IccApiException) {
                when (e.error.kind) {
                    ApiError.Kind.Network -> Unit // still offline, keep for next round
                    ApiError.Kind.Unauthorized -> {
                        Napier.w("Session expired during replay, keeping scans", tag = "ScanQueue")
                        break
                    }
                    else -> {
                        Napier.w("Dropping unreplayable scan: ${e.error.message}", tag = "ScanQueue")
                        handled += scan
                        // A 409 means the person is already checked in: present, not refused.
                        if (e.error.kind == ApiError.Kind.Conflict) _alreadyPresent.tryEmit(scan)
                        else _rejected.tryEmit(scan)
                    }
                }
            }
        }
        mutex.withLock {
            // Identity-based so a duplicate scan enqueued meanwhile is not removed with its twin.
            _pending.value = _pending.value.filterNot { pending -> handled.any { it === pending } }
            if (handled.isNotEmpty()) store.save(_pending.value)
        }
    }
}
