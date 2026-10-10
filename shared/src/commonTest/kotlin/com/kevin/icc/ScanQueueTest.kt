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
import kotlinx.coroutines.flow.MutableStateFlow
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
        var failWith: ApiError.Kind? = null
        var onScan: suspend () -> Unit = {}

        override suspend fun scan(token: String, serviceId: Int): ScanResult {
            onScan()
            if (shouldFailWithNetwork) {
                throw IccApiException(ApiError(null, "No net", ApiError.Kind.Network))
            }
            failWith?.let { throw IccApiException(ApiError(null, "x", it)) }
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

    @Test
    fun scanEnqueuedDuringReplay_isNotLost() = runTest {
        val repo = FakeAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity(), backgroundScope)
        repo.shouldFailWithNetwork = true
        queue.submit("a", 1)
        repo.shouldFailWithNetwork = false

        // While "a" is being replayed, a new scan fails and gets queued.
        var injected = false
        repo.onScan = {
            if (!injected) {
                injected = true
                repo.shouldFailWithNetwork = true
                queue.submit("b", 1)
                repo.shouldFailWithNetwork = false
            }
        }
        queue.replay()

        assertEquals(listOf("b"), queue.pending.value.map { it.token })
    }

    @Test
    fun serverError_isQueuedNotDropped() = runTest {
        val repo = FakeAttendanceRepo()
        val queue = ScanQueue(repo, FakeConnectivity(), backgroundScope)
        repo.failWith = ApiError.Kind.Server

        val outcome = queue.submit("a", 1).getOrThrow()

        assertEquals(com.kevin.icc.data.offline.SubmitOutcome.Queued, outcome)
        queue.replay()
        assertEquals(1, queue.pending.value.size, "a 5xx during replay must keep the scan")
        repo.failWith = ApiError.Kind.NotFound
        queue.replay()
        assertEquals(0, queue.pending.value.size, "a definitive 4xx drops it")
    }

    private class MemorySettings : com.kevin.icc.core.settings.AppSettings {
        var scans: String? = null
        override fun isBiometricEnabled() = false
        override fun setBiometricEnabled(enabled: Boolean) = Unit
        override fun loadPendingScans() = scans
        override fun savePendingScans(json: String?) { scans = json }
    }

    @Test
    fun pendingScans_surviveARestart() = runTest {
        val repo = FakeAttendanceRepo()
        val settings = MemorySettings()
        val queue = ScanQueue(repo, FakeConnectivity(), backgroundScope, settings)
        repo.shouldFailWithNetwork = true
        queue.submit("a", 1)
        queue.submit("a", 1) // same badge twice stays two entries
        queue.submit("b", 2)

        // "Process death": a fresh queue over the same storage.
        val restored = ScanQueue(repo, FakeConnectivity(), backgroundScope, settings)
        assertEquals(listOf("a", "a", "b"), restored.pending.value.map { it.token })

        repo.shouldFailWithNetwork = false
        restored.replay()
        assertEquals(0, restored.pending.value.size)
        assertEquals(null, settings.scans, "an empty queue clears the storage")
    }
}
