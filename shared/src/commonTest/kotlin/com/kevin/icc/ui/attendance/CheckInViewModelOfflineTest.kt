package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The check-in screen shows when the phone is offline and how many scans wait on it. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelOfflineTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class OfflineRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.InternalServerError) }), GlobalErrorBus())
    ) {
        var offline = true
        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult =
            if (offline) throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) else ScanResult("ok", "Jean")
    }

    private object NoHaptic : HapticFeedback {
        override fun success() {}
        override fun error() {}
        override fun warning() {}
        override fun selection() {}
    }

    private class FakeConnectivity : ConnectivityObserver {
        override val isConnected = MutableStateFlow(false)
    }

    @Test
    fun offlineStateAndPendingScansAreExposed() = runTest(dispatcher) {
        val repo = OfflineRepo()
        val connectivity = FakeConnectivity()
        val viewModel = CheckInViewModel(1, repo, ScanQueue(repo, connectivity, backgroundScope), NoHaptic)
        runCurrent()
        assertTrue(viewModel.state.value.isOffline)

        viewModel.onBadgeScanned("a")
        viewModel.onBadgeScanned("b")
        runCurrent()
        assertEquals(2, viewModel.state.value.pendingCount)

        // Network back: the queue replays and the screen leaves the offline state.
        repo.offline = false
        connectivity.isConnected.value = true
        runCurrent()
        assertFalse(viewModel.state.value.isOffline)
        assertEquals(0, viewModel.state.value.pendingCount)
    }
}
