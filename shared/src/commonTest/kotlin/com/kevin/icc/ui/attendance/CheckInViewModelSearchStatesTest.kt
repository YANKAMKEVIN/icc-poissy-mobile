package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.UserSummary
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

/** The manual search sheet must tell "searching", "no member found" and "search failed" apart. */
@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelSearchStatesTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private class FakeRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.InternalServerError) }), GlobalErrorBus())
    ) {
        var failing = false
        override suspend fun search(query: String): List<UserSummary> {
            if (failing) throw IccApiException(ApiError(null, "offline", ApiError.Kind.Network))
            return listOf(UserSummary(1, "Jean Dupont")).filter { it.name.contains(query, ignoreCase = true) }
        }
    }

    private object NoHaptic : HapticFeedback {
        override fun success() {}
        override fun error() {}
        override fun warning() {}
        override fun selection() {}
    }

    private object Online : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    @Test
    fun aFailedSearchIsReportedAndRetryRecovers() = runTest(dispatcher) {
        val repo = FakeRepo().apply { failing = true }
        val viewModel = CheckInViewModel(1, repo, ScanQueue(repo, Online, backgroundScope), NoHaptic)

        viewModel.onQueryChange("Jea")
        assertTrue(viewModel.state.value.searching, "searching is shown as soon as the query is long enough")
        runCurrent()
        assertTrue(viewModel.state.value.searchFailed)
        assertFalse(viewModel.state.value.searching)

        repo.failing = false
        viewModel.retrySearch()
        runCurrent()
        assertFalse(viewModel.state.value.searchFailed)
        assertEquals(listOf("Jean Dupont"), viewModel.state.value.results.map { it.name })
    }

    @Test
    fun noMatchIsAnEmptyResultNotAFailure() = runTest(dispatcher) {
        val repo = FakeRepo()
        val viewModel = CheckInViewModel(1, repo, ScanQueue(repo, Online, backgroundScope), NoHaptic)

        viewModel.onQueryChange("Zyx")
        runCurrent()
        assertFalse(viewModel.state.value.searchFailed)
        assertFalse(viewModel.state.value.searching)
        assertTrue(viewModel.state.value.results.isEmpty())
    }

    @Test
    fun typingAgainClearsThePreviousFailure() = runTest(dispatcher) {
        val repo = FakeRepo().apply { failing = true }
        val viewModel = CheckInViewModel(1, repo, ScanQueue(repo, Online, backgroundScope), NoHaptic)

        viewModel.onQueryChange("Jea")
        runCurrent()
        assertTrue(viewModel.state.value.searchFailed)
        viewModel.onQueryChange("J")
        assertFalse(viewModel.state.value.searchFailed)
    }
}
