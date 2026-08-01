package com.kevin.icc

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import io.ktor.client.HttpClient
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ScanQueueTest {

    // A real remote is required by the base constructor but is never used, since scan() is overridden.
    private class FakeAttendanceRepo :
        AttendanceRepository(IccRemoteDataSource(HttpClient(), GlobalErrorBus())) {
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

    @Test
    fun testOfflineBuffering() = runTest {
        val repo = FakeAttendanceRepo()
        val queue = ScanQueue(repo)

        // 1. Success case
        queue.submit("token1", 1)
        assertEquals(1, repo.scanCount)
        assertEquals(0, queue.pending.value.size)

        // 2. Network failure case
        repo.shouldFailWithNetwork = true
        queue.submit("token2", 1)
        assertEquals(1, repo.scanCount) // Didn't increment
        assertEquals(1, queue.pending.value.size)
        assertEquals("token2", queue.pending.value.first().token)

        // 3. Replay when back online
        repo.shouldFailWithNetwork = false
        queue.replay()
        assertEquals(2, repo.scanCount)
        assertEquals(0, queue.pending.value.size)
    }
}
