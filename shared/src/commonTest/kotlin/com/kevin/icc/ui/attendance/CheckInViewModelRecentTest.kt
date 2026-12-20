package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.core.platform.ScanSounds
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import com.kevin.icc.domain.model.UserSummary
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** "Derniers pointages": who was just checked in, when, and how, without rescanning a badge. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelRecentTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class FakeRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.InternalServerError) }), GlobalErrorBus())
    ) {
        var answer: () -> ScanResult = { ScanResult(status = "ok", user = "Jean") }
        /** Per-badge answer; when set it wins over [answer]. */
        var byToken: ((String) -> ScanResult)? = null
        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult = byToken?.invoke(token) ?: answer()
        override suspend fun checkInMember(userId: Int, serviceId: Int, scannedAt: String) = ScanResult(status = "ok")
        override suspend fun checkInChild(serviceId: Int, scannedAt: String, idempotencyKey: String) = ScanResult(status = "ok")
    }

    private object NoHaptic : HapticFeedback {
        override fun success() = Unit
        override fun error() = Unit
        override fun warning() = Unit
        override fun selection() = Unit
    }

    private class FakeConnectivity(online: Boolean) : ConnectivityObserver {
        override val isConnected = MutableStateFlow(online)
    }

    private fun TestScope.viewModel(repo: FakeRepo, connectivity: ConnectivityObserver = FakeConnectivity(true)) =
        CheckInViewModel(1, repo, ScanQueue(repo, connectivity, backgroundScope), NoHaptic, ScanSounds.Silent) { "10:42" }

    @Test
    fun recordedScansAndManualCheckInsAreListedNewestFirst() = runTest(dispatcher) {
        val repo = FakeRepo()
        val vm = viewModel(repo)
        vm.onBadgeScanned("a")
        runCurrent()
        vm.checkInMember(UserSummary(id = 7, name = "Marie Dupont"))
        runCurrent()

        val recent = vm.state.value.recent
        assertEquals(listOf("Marie Dupont", "Jean"), recent.map { it.name })
        assertEquals(listOf(CheckInMode.Manual, CheckInMode.Qr), recent.map { it.mode })
        assertTrue(recent.all { it.time == "10:42" && !it.pending })
    }

    @Test
    fun aBadgeAlreadyPresentAddsNoLine() = runTest(dispatcher) {
        val repo = FakeRepo().apply { answer = { ScanResult(status = "already", user = "Jean") } }
        val vm = viewModel(repo)
        vm.onBadgeScanned("a")
        runCurrent()
        assertEquals(emptyList(), vm.state.value.recent)
    }

    @Test
    fun anOfflineScanIsPendingUntilTheQueueSendsIt() = runTest(dispatcher) {
        val repo = FakeRepo().apply { answer = { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) } }
        val connectivity = FakeConnectivity(false)
        val vm = viewModel(repo, connectivity)
        vm.onBadgeScanned("a")
        runCurrent()
        assertEquals(listOf(true), vm.state.value.recent.map { it.pending })

        repo.answer = { ScanResult(status = "ok", user = "Jean") }
        connectivity.isConnected.value = true
        runCurrent()
        assertEquals(listOf(false), vm.state.value.recent.map { it.pending })
    }

    @Test
    fun anOfflineScanRefusedWhenSentIsMarkedRefusedNotQr() = runTest(dispatcher) {
        val repo = FakeRepo().apply { answer = { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) } }
        val connectivity = FakeConnectivity(false)
        val vm = viewModel(repo, connectivity)
        vm.onBadgeScanned("a")
        vm.onBadgeScanned("b")
        runCurrent()

        repo.answer = { throw IccApiException(ApiError(null, "unknown badge", ApiError.Kind.NotFound)) }
        connectivity.isConnected.value = true
        runCurrent()

        val recent = vm.state.value.recent
        assertEquals(listOf(false, false), recent.map { it.pending })
        assertEquals(listOf(true, true), recent.map { it.rejected })
    }

    @Test
    fun onlyTheRefusedOneOfTwoQueuedScansIsMarked() = runTest(dispatcher) {
        val repo = FakeRepo().apply { answer = { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) } }
        val connectivity = FakeConnectivity(false)
        val vm = viewModel(repo, connectivity)
        vm.onBadgeScanned("good")
        vm.onBadgeScanned("bad")
        runCurrent()

        repo.byToken = { token ->
            if (token == "bad") throw IccApiException(ApiError(null, "unknown badge", ApiError.Kind.NotFound))
            ScanResult(status = "ok")
        }
        connectivity.isConnected.value = true
        runCurrent()

        // Newest first: "bad" then "good".
        assertEquals(listOf(true, false), vm.state.value.recent.map { it.rejected })
        assertEquals(listOf(false, false), vm.state.value.recent.map { it.pending })
    }

    @Test
    fun anOfflineScanAlreadyPresentWhenSentIsMarkedAlreadyPresent() = runTest(dispatcher) {
        val repo = FakeRepo().apply { answer = { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) } }
        val connectivity = FakeConnectivity(false)
        val vm = viewModel(repo, connectivity)
        vm.onBadgeScanned("twice")
        vm.onBadgeScanned("new")
        runCurrent()

        repo.byToken = { token ->
            if (token == "twice") throw IccApiException(ApiError(null, "already", ApiError.Kind.Conflict))
            ScanResult(status = "ok")
        }
        connectivity.isConnected.value = true
        runCurrent()

        // Newest first: "new" then "twice".
        val recent = vm.state.value.recent
        assertEquals(listOf(false, true), recent.map { it.alreadyPresent })
        assertEquals(listOf(false, false), recent.map { it.rejected })
        assertEquals(listOf(false, false), recent.map { it.pending })
    }

    @Test
    fun anUndoneChildLeavesTheList() = runTest(dispatcher) {
        val vm = viewModel(FakeRepo())
        vm.checkInChild()
        vm.checkInChild()
        assertEquals(2, vm.state.value.recent.count { it.mode == CheckInMode.Child })
        vm.undoLastChild()
        assertEquals(1, vm.state.value.recent.count { it.mode == CheckInMode.Child })
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, vm.state.value.recent.count { it.mode == CheckInMode.Child })
    }

    @Test
    fun onlyTheLatestTwentyAreKept() = runTest(dispatcher) {
        val vm = viewModel(FakeRepo())
        repeat(25) { vm.onBadgeScanned("t$it") }
        runCurrent()
        assertEquals(CheckInViewModel.RECENT_MAX, vm.state.value.recent.size)
    }
}
