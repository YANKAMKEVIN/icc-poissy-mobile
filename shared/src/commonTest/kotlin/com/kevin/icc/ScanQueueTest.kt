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

        override suspend fun scan(token: String, serviceId: Int): ScanResult {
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
}
