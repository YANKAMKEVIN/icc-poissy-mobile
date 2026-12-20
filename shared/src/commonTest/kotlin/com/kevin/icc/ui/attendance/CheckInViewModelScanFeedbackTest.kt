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

/** After a badge scan, success, duplicate, offline and refusal must each give a distinct feedback. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelScanFeedbackTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class FakeRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.InternalServerError) }), GlobalErrorBus())
    ) {
        var answer: () -> ScanResult = { ScanResult(status = "ok", user = "Jean") }
        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult = answer()
    }

    private class RecordingHaptic : HapticFeedback {
        val calls = mutableListOf<String>()
        override fun success() { calls += "success" }
        override fun error() { calls += "error" }
        override fun warning() { calls += "warning" }
        override fun selection() { calls += "selection" }
    }

    private object Online : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    private fun scan(answer: () -> ScanResult): Pair<Feedback?, List<String>> {
        val repo = FakeRepo().apply { this.answer = answer }
        val haptic = RecordingHaptic()
        var result: Pair<Feedback?, List<String>> = null to emptyList()
        runTest(dispatcher) {
            val viewModel = CheckInViewModel(1, repo, ScanQueue(repo, Online, backgroundScope), haptic)
            viewModel.onBadgeScanned("token")
            runCurrent()
            result = viewModel.state.value.feedback to haptic.calls.toList()
        }
        return result
    }

    @Test
    fun newPresenceIsASuccessNamingTheMember() {
        val (feedback, haptics) = scan { ScanResult(status = "ok", user = "Jean") }
        assertEquals(Feedback("Jean enregistré", FeedbackKind.Success), feedback)
        assertEquals(listOf("success"), haptics)
    }

    @Test
    fun badgeAlreadyScannedIsReportedAsDuplicateNotSuccess() {
        val (feedback, haptics) = scan { ScanResult(status = "already", user = "Jean") }
        assertEquals(Feedback("Jean déjà présent", FeedbackKind.AlreadyPresent), feedback)
        assertEquals(listOf("warning"), haptics)
    }

    @Test
    fun offlineScanIsReportedAsQueuedNotSuccess() {
        val (feedback, haptics) = scan { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) }
        assertEquals(Feedback(null, FeedbackKind.Queued), feedback)
        assertEquals(listOf("warning"), haptics)
    }

    @Test
    fun conflictIsADuplicateAndOtherRefusalsAreErrors() {
        val (duplicate, _) = scan { throw IccApiException(ApiError(409, "Déjà scanné", ApiError.Kind.Conflict)) }
        assertEquals(FeedbackKind.AlreadyPresent, duplicate?.kind)
        val (refused, haptics) = scan { throw IccApiException(ApiError(400, "Badge invalide", ApiError.Kind.BadRequest)) }
        assertEquals(Feedback("Badge invalide", FeedbackKind.Error), refused)
        assertEquals(listOf("error"), haptics)
    }
}
