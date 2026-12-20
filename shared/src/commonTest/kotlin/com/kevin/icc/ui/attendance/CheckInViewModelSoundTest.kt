package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.core.platform.ScanSounds
import com.kevin.icc.core.platform.SwitchableScanSounds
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

/** Each check-in result plays its own sound, and none when the usher turned sounds off. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelSoundTest {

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

    private object NoHaptic : HapticFeedback {
        override fun success() = Unit
        override fun error() = Unit
        override fun warning() = Unit
        override fun selection() = Unit
    }

    private class RecordingSounds : ScanSounds {
        val played = mutableListOf<String>()
        override fun recorded() { played += "recorded" }
        override fun warning() { played += "warning" }
        override fun refused() { played += "refused" }
    }

    private object Online : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    private fun soundsFor(enabled: Boolean = true, answer: () -> ScanResult): List<String> {
        val repo = FakeRepo().apply { this.answer = answer }
        val sounds = RecordingSounds()
        runTest(dispatcher) {
            val viewModel = CheckInViewModel(
                1, repo, ScanQueue(repo, Online, backgroundScope), NoHaptic,
                SwitchableScanSounds(sounds) { enabled }
            )
            viewModel.onBadgeScanned("token")
            runCurrent()
        }
        return sounds.played
    }

    @Test
    fun recordedAlreadyPresentAndRefusedSoundDifferent() {
        assertEquals(listOf("recorded"), soundsFor { ScanResult(status = "ok", user = "Jean") })
        assertEquals(listOf("warning"), soundsFor { ScanResult(status = "already", user = "Jean") })
        assertEquals(
            listOf("refused"),
            soundsFor { throw IccApiException(ApiError(400, "Badge invalide", ApiError.Kind.BadRequest)) }
        )
    }

    @Test
    fun queuedOfflineScanSoundsLikeAWarning() {
        assertEquals(
            listOf("warning"),
            soundsFor { throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network)) }
        )
    }

    @Test
    fun noSoundWhenTurnedOff() {
        assertEquals(emptyList(), soundsFor(enabled = false) { ScanResult(status = "ok", user = "Jean") })
    }
}
