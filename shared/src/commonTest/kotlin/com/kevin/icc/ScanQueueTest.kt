package com.kevin.icc

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ScanQueueTest {

    private class FakeAttendanceRepo :
        AttendanceRepository(IccRemoteDataSource(io.ktor.client.HttpClient(io.ktor.client.engine.mock.MockEngine {
            respond(
                content = "",
                status = io.ktor.http.HttpStatusCode.OK,
                headers = io.ktor.http.headersOf(io.ktor.http.HttpHeaders.ContentType, "application/json")
            )
        }), GlobalErrorBus())) {
        var scanCount = 0
        var shouldFailWithNetwork = false

        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult {
            if (shouldFailWithNetwork) {
                throw IccApiException(ApiError(null, "No net", ApiError.Kind.Network))
            }
            scanCount++
            return ScanResult(status = "ok", user = "Test")
        }
    }

    private class FakeConnectivity : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun testOfflineBuffering() = runTest {
        val repo = FakeAttendanceRepo()
        val connectivity = FakeConnectivity()
        val queue = ScanQueue(repo, connectivity, backgroundScope)

        // 1. Success case
        queue.submit("token1", 1)
        assertEquals(1, repo.scanCount)

        // 2. Network failure case
        repo.shouldFailWithNetwork = true
        queue.submit("token2", 1)
        assertEquals(1, repo.scanCount)
        assertEquals(1, queue.pending.value.size)

        // 3. Manual Replay
        repo.shouldFailWithNetwork = false
        queue.replay()

        assertEquals(2, repo.scanCount)
        assertEquals(0, queue.pending.value.size)
    }

    /** Scripted repo: per-token behaviour for replay tests. */
    private class ScriptedAttendanceRepo : AttendanceRepository(IccRemoteDataSource(
        HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), GlobalErrorBus()
    )) {
        val sent = mutableListOf<String>()
        var failKind: ApiError.Kind? = null
        val offlineTokens = mutableSetOf<String>()
        val gates = mutableMapOf<String, CompletableDeferred<Unit>>()
        /** Badges the server answers with a 200 "already" status. */
        val alreadyTokens = mutableSetOf<String>()

        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult {
            gates[token]?.await()
            if (token in offlineTokens) throw IccApiException(ApiError(null, "No net", ApiError.Kind.Network))
            failKind?.let { throw IccApiException(ApiError(null, "fail", it)) }
            sent += token
            return ScanResult(status = if (token in alreadyTokens) "already" else "ok", user = "Test")
        }
    }

    @Test
    fun scanQueuedDuringReplayIsNotLost() = runTest {
        val repo = ScriptedAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity().apply { isConnected.value = false }, backgroundScope)

        repo.offlineTokens += "old"
        queue.submit("old", 1)

        // The replay of "old" is slow; while it is in flight, "new" fails and is queued.
        repo.offlineTokens.clear()
        repo.offlineTokens += "new"
        val gate = CompletableDeferred<Unit>()
        repo.gates["old"] = gate
        val replay = launch { queue.replay() }
        testScheduler.advanceUntilIdle()
        queue.submit("new", 1)
        assertEquals(listOf("old", "new"), queue.pending.value.map { it.token })

        gate.complete(Unit)
        replay.join()

        assertEquals(listOf("old"), repo.sent)
        assertEquals(listOf("new"), queue.pending.value.map { it.token })
    }

    @Test
    fun unauthorizedDuringReplayKeepsTheScan() = runTest {
        val repo = ScriptedAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity().apply { isConnected.value = false }, backgroundScope)

        repo.failKind = ApiError.Kind.Network
        queue.submit("a", 1)
        queue.submit("b", 1)

        repo.failKind = ApiError.Kind.Unauthorized
        queue.replay()
        assertEquals(listOf("a", "b"), queue.pending.value.map { it.token })

        repo.failKind = null
        queue.replay()
        assertEquals(listOf("a", "b"), repo.sent)
        assertEquals(0, queue.pending.value.size)
    }

    /** Network failure first, then each send waits for [gate] before succeeding. */
    private class GatedRepo : AttendanceRepository(IccRemoteDataSource(
        HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), GlobalErrorBus()
    )) {
        var offline = true
        val gate = CompletableDeferred<Unit>()
        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult {
            if (offline) throw IccApiException(ApiError(null, "No net", ApiError.Kind.Network))
            gate.await()
            return ScanResult(status = "ok")
        }
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun aReplayIsFlaggedWhileRunningAndRemembersWhenItWasTried() = runTest {
        val repo = GatedRepo()
        val queue = ScanQueue(repo, FakeConnectivity(), backgroundScope, clock = { "10:42" })
        queue.submit("t", 1)
        assertEquals(null, queue.lastAttempt.value)
        assertEquals(false, queue.replaying.value)

        repo.offline = false
        val replay = launch { queue.replay() }
        advanceUntilIdle()
        assertEquals(true, queue.replaying.value)
        assertEquals("10:42", queue.lastAttempt.value)

        repo.gate.complete(Unit)
        replay.join()
        assertEquals(false, queue.replaying.value)
        assertEquals(0, queue.pending.value.size)
    }

    @Test
    fun aScanRefusedOnReplayIsReportedButNotADuplicate() = runTest {
        val repo = ScriptedAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity().apply { isConnected.value = false }, backgroundScope)
        val rejected = mutableListOf<String>()
        backgroundScope.launch { queue.rejected.collect { rejected += it.token } }
        testScheduler.runCurrent()

        repo.failKind = ApiError.Kind.Network
        queue.submit("unknown", 1)
        repo.failKind = ApiError.Kind.NotFound
        queue.replay()
        testScheduler.runCurrent()
        assertEquals(listOf("unknown"), rejected)
        assertEquals(0, queue.pending.value.size)

        // 409: the person is already checked in, which is not a refusal.
        repo.failKind = ApiError.Kind.Network
        queue.submit("twice", 1)
        repo.failKind = ApiError.Kind.Conflict
        queue.replay()
        testScheduler.runCurrent()
        assertEquals(listOf("unknown"), rejected)
        assertEquals(0, queue.pending.value.size)
    }

    @Test
    fun aScanAlreadyPresentOnReplayIsReportedAsSuch() = runTest {
        val repo = ScriptedAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity().apply { isConnected.value = false }, backgroundScope)
        val already = mutableListOf<String>()
        val rejected = mutableListOf<String>()
        backgroundScope.launch { queue.alreadyPresent.collect { already += it.token } }
        backgroundScope.launch { queue.rejected.collect { rejected += it.token } }
        testScheduler.runCurrent()

        // 409 on replay.
        repo.failKind = ApiError.Kind.Network
        queue.submit("conflict", 1)
        repo.failKind = ApiError.Kind.Conflict
        queue.replay()
        testScheduler.runCurrent()
        assertEquals(listOf("conflict"), already)

        // 200 with an "already" status on replay; a plain success is not reported.
        repo.failKind = ApiError.Kind.Network
        queue.submit("again", 1)
        queue.submit("fresh", 1)
        repo.failKind = null
        repo.alreadyTokens += "again"
        queue.replay()
        testScheduler.runCurrent()
        assertEquals(listOf("conflict", "again"), already)
        assertEquals(emptyList(), rejected)
        assertEquals(0, queue.pending.value.size)
    }
}
