package com.kevin.icc.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.core.platform.ScanSounds
import com.kevin.icc.core.util.currentTimeLabel
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.offline.PendingScan
import com.kevin.icc.data.offline.ScanOutcome
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.Gender
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import com.kevin.icc.domain.model.UserSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** How a check-in went, so the banner, its colour, the frame flash and the vibration never look alike. */
enum class FeedbackKind { Success, AlreadyPresent, Queued, Error }

/** [message] null: the screen shows the default text of [kind]. */
data class Feedback(val message: String?, val kind: FeedbackKind) {
    val isError: Boolean get() = kind == FeedbackKind.Error
}

/** How someone was checked in, shown next to each line of "Derniers pointages". */
enum class CheckInMode { Qr, Manual, Guest, Child }

/**
 * One check-in made on this phone during the session. [name] is null when unknown (a badge
 * the server did not name, an anonymous guest, a child); [pending] while the scan waits offline.
 */
data class RecentCheckIn(
    val id: Long,
    val name: String?,
    val time: String,
    val mode: CheckInMode,
    val pending: Boolean = false,
    internal val token: String? = null,
    /** A queued scan the server refused when it was finally sent: it was not recorded. */
    val rejected: Boolean = false,
    /** A queued scan the server answered "already present" when it was finally sent (409). */
    val alreadyPresent: Boolean = false
)

data class CheckInUiState(
    val serviceId: Int,
    val count: Int = 0,
    val query: String = "",
    val results: List<UserSummary> = emptyList(),
    val searching: Boolean = false,
    /** The last member search failed (network, server): the sheet offers to retry instead of "no result". */
    val searchFailed: Boolean = false,
    val feedback: Feedback? = null,
    val pendingCount: Int = 0,
    /** No network: scans are kept on the phone and sent when it comes back. */
    val isOffline: Boolean = false,
    /** A -12 ans add is within its undo window and can still be cancelled before it reaches the server. */
    val canUndoChild: Boolean = false,
    /** Latest check-ins of the session, newest first, at most [CheckInViewModel.RECENT_MAX]. */
    val recent: List<RecentCheckIn> = emptyList()
)

class CheckInViewModel(
    private val serviceId: Int,
    private val attendance: AttendanceRepository,
    private val scanQueue: ScanQueue,
    private val haptic: HapticFeedback,
    private val sounds: ScanSounds = ScanSounds.Silent,
    /** Wall-clock "HH:mm" of a check-in; injectable for tests. */
    private val clock: () -> String = ::currentTimeLabel
) : ViewModel() {

    private val _state = MutableStateFlow(CheckInUiState(serviceId))
    val state: StateFlow<CheckInUiState> = _state.asStateFlow()

    private var countJob: Job? = null
    private var feedbackJob: Job? = null
    private var searchJob: Job? = null

    // Displayed count = server truth + optimistic -12 ans not yet committed.
    private var serverCount = 0
    private var pendingChild = 0
    private val childJobs = ArrayDeque<Job>()
    /** The "Derniers pointages" line of each -12 ans add, removed if the add is undone or fails. */
    private val childEntries = mutableMapOf<Job, Long>()
    private var nextRecentId = 0L
    private fun displayed() = serverCount + pendingChild

    /** Updates the "Derniers pointages" line of a queued scan the replay has just settled. */
    private fun markReplayed(scan: PendingScan, change: (RecentCheckIn) -> RecentCheckIn) {
        if (scan.serviceId != serviceId) return
        _state.update { s ->
            // The oldest line of that badge still waiting (or just released) is the one replayed.
            val target = s.recent.lastOrNull { it.token == scan.token && !it.rejected && !it.alreadyPresent }
            s.copy(recent = s.recent.map { r -> if (r === target) change(r) else r })
        }
    }

    init {
        viewModelScope.launch {
            scanQueue.isOnline.collect { online -> _state.update { it.copy(isOffline = !online) } }
        }
        // A queued scan refused on replay is marked as such, instead of passing for a recorded "QR";
        // one that comes back "already present" says so too.
        viewModelScope.launch {
            scanQueue.rejected.collect { scan -> markReplayed(scan) { it.copy(pending = false, rejected = true) } }
        }
        viewModelScope.launch {
            scanQueue.alreadyPresent.collect { scan -> markReplayed(scan) { it.copy(pending = false, alreadyPresent = true) } }
        }
        // The pending-scans badge tracks a local flow — always safe to observe.
        viewModelScope.launch {
            scanQueue.pending.collect { pending ->
                val oldSize = _state.value.pendingCount
                // A queued scan stays "en attente d'envoi" in the recent list while it is still in the queue.
                val waiting = pending.filter { it.serviceId == serviceId }.map { it.token }.toSet()
                _state.update { s ->
                    s.copy(
                        pendingCount = pending.size,
                        recent = s.recent.map { r -> if (r.pending && r.token !in waiting) r.copy(pending = false) else r }
                    )
                }
                // If the queue just cleared, refresh the count to show replayed scans in the total
                if (oldSize > 0 && pending.isEmpty()) {
                    refreshCount()
                }
            }
        }
    }

    /** Auto-refresh the present count while visible, so parallel ushers see the total rise live. */
    fun startPolling() {
        if (countJob?.isActive == true) return
        countJob = viewModelScope.launch {
            while (isActive) {
                refreshCountOnce()
                delay(15_000)
            }
        }
    }

    fun stopPolling() {
        countJob?.cancel()
        countJob = null
    }

    fun refreshCount() {
        viewModelScope.launch { refreshCountOnce() }
    }

    private suspend fun refreshCountOnce() {
        runCatching { attendance.count(serviceId) }
            .onSuccess { c -> serverCount = c; _state.update { it.copy(count = displayed()) } }
    }

    /** Scan a badge; offline scans are queued, errors surfaced. */
    fun onBadgeScanned(token: String) {
        viewModelScope.launch {
            scanQueue.submit(token, serviceId)
                .onSuccess { outcome ->
                    when (outcome) {
                        is ScanOutcome.Sent -> {
                            showResult(outcome.result, fallbackName = null)
                            if (!outcome.result.alreadyPresent) addRecent(outcome.result.user, CheckInMode.Qr)
                            refreshCount()
                        }
                        // Offline: kept for replay, not counted yet. Say so instead of "Présence enregistrée".
                        ScanOutcome.Queued -> {
                            signalWarning()
                            addRecent(null, CheckInMode.Qr, pendingToken = token)
                            show(null, FeedbackKind.Queued)
                        }
                    }
                }
                .onFailure { e ->
                    val error = (e as? IccApiException)?.error
                    if (error?.kind == com.kevin.icc.domain.model.ApiError.Kind.Conflict) {
                        signalWarning()
                        show(error.userMessage(), FeedbackKind.AlreadyPresent)
                    } else {
                        signalRefused()
                        show(error?.userMessage() ?: "Scan refusé", FeedbackKind.Error)
                    }
                }
        }
    }

    fun onQueryChange(value: String) {
        _state.update { it.copy(query = value, searchFailed = false) }
        // Only the latest query may publish results: a slow response for an older query
        // must not overwrite the current one.
        searchJob?.cancel()
        if (value.trim().length < AttendanceRepository.MIN_QUERY) {
            _state.update { it.copy(results = emptyList(), searching = false) }
            return
        }
        // Marked as searching right away, so the sheet never flashes "no result" before the request starts.
        _state.update { it.copy(searching = true) }
        searchJob = viewModelScope.launch {
            try {
                val r = attendance.search(value)
                _state.update { it.copy(results = r, searching = false, searchFailed = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(results = emptyList(), searching = false, searchFailed = true) }
            }
        }
    }

    /** "Réessayer" after a failed search: same query again. */
    fun retrySearch() = onQueryChange(_state.value.query)

    fun onQueryClear() {
        searchJob?.cancel()
        _state.update { it.copy(query = "", results = emptyList(), searching = false, searchFailed = false) }
    }

    fun checkInMember(member: UserSummary) = submitResult(CheckInMode.Manual, member.name) {
        attendance.checkInMember(member.id, serviceId)
    }

    fun checkInGuest(firstname: String, lastname: String, gender: Gender?, firstVisit: Boolean) =
        submitResult(CheckInMode.Guest, "$firstname $lastname".trim().ifBlank { null }) {
            attendance.checkInGuest(serviceId, firstname, lastname, gender, firstVisit)
        }

    /**
     * -12 ans quick-add with an undo window: the count rises immediately, but the server POST is
     * deferred by [UNDO_WINDOW_MS]. Tapping "Annuler" before it fires cancels it entirely, so a
     * mis-tap never reaches the server. The VM is retained at Activity scope, so deferred commits
     * still complete after leaving the screen.
     */
    fun checkInChild() {
        pendingChild += 1
        _state.update { it.copy(count = displayed(), canUndoChild = true) }
        lateinit var job: Job
        job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            delay(UNDO_WINDOW_MS)
            // Past the undo window: from here on the add is being sent and can no longer be
            // cancelled, so it leaves the undo stack (itself, not whichever job is first).
            childJobs.remove(job)
            _state.update { it.copy(canUndoChild = childJobs.isNotEmpty()) }
            commitOneChild(childEntries.remove(job))
        }
        childJobs.addLast(job)
        childEntries[job] = addRecent(null, CheckInMode.Child)
        job.start()
    }

    private suspend fun commitOneChild(entryId: Long?) {
        try {
            attendance.checkInChild(serviceId)
            serverCount += 1
        } catch (e: IccApiException) {
            removeRecent(entryId)
            _state.update { it.copy(feedback = Feedback(e.error.userMessage(), FeedbackKind.Error)) }
        } finally {
            pendingChild = (pendingChild - 1).coerceAtLeast(0)
            _state.update { it.copy(count = displayed(), canUndoChild = childJobs.isNotEmpty()) }
        }
    }

    /** Cancel the most recent, not-yet-sent -12 ans add. */
    fun undoLastChild() {
        val job = childJobs.removeLastOrNull() ?: return
        job.cancel()
        removeRecent(childEntries.remove(job))
        pendingChild = (pendingChild - 1).coerceAtLeast(0)
        _state.update {
            it.copy(count = displayed(), canUndoChild = childJobs.isNotEmpty())
        }
        show("−12 ans retiré", FeedbackKind.Success)
    }

    fun retryPending() { viewModelScope.launch { scanQueue.replay(); refreshCount() } }

    fun dismissFeedback() {
        feedbackJob?.cancel()
        _state.update { it.copy(feedback = null) }
    }

    private fun submitResult(mode: CheckInMode, name: String?, block: suspend () -> ScanResult) {
        viewModelScope.launch {
            try {
                val result = block()
                showResult(result, fallbackName = "Membre")
                if (!result.alreadyPresent) addRecent(name ?: result.user, mode)
                _state.update { it.copy(query = "", results = emptyList()) }
                refreshCount()
            } catch (e: IccApiException) {
                signalRefused()
                show(e.error.userMessage(), FeedbackKind.Error)
            }
        }
    }

    /** "Jean déjà présent" (amber, warning vibration) vs "Jean enregistré" (green, success vibration). */
    private fun showResult(result: ScanResult, fallbackName: String?) {
        val name = result.user ?: fallbackName
        if (result.alreadyPresent) {
            signalWarning()
            show(name?.let { "$it déjà présent" }, FeedbackKind.AlreadyPresent)
        } else {
            signalRecorded()
            show(name?.let { "$it enregistré" } ?: "Présence enregistrée", FeedbackKind.Success)
        }
    }

    /** Adds a line on top of "Derniers pointages" and returns its id. */
    private fun addRecent(name: String?, mode: CheckInMode, pendingToken: String? = null): Long {
        val id = nextRecentId++
        val entry = RecentCheckIn(id, name, clock(), mode, pending = pendingToken != null, token = pendingToken)
        _state.update { it.copy(recent = (listOf(entry) + it.recent).take(RECENT_MAX)) }
        return id
    }

    private fun removeRecent(id: Long?) {
        if (id == null) return
        _state.update { s -> s.copy(recent = s.recent.filterNot { it.id == id }) }
    }

    // Vibration and sound always go together, so the eyes can stay on the person at the door.
    private fun signalRecorded() { haptic.success(); sounds.recorded() }
    private fun signalWarning() { haptic.warning(); sounds.warning() }
    private fun signalRefused() { haptic.error(); sounds.refused() }

    private fun show(message: String?, kind: FeedbackKind) {
        feedbackJob?.cancel()
        _state.update { it.copy(feedback = Feedback(message, kind)) }
        feedbackJob = viewModelScope.launch {
            delay(3_000)
            _state.update { it.copy(feedback = null) }
        }
    }

    companion object {
        /** How many check-ins "Derniers pointages" keeps. */
        const val RECENT_MAX = 20

        /** Grace period before a -12 ans add is actually sent, during which it can be undone. */
        private const val UNDO_WINDOW_MS = 4_000L
    }
}
