package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.UserSummary
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelSearchTest {

    /** Each search waits for its own gate, so responses can be completed in any order. */
    private class GatedSearchRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), GlobalErrorBus())
    ) {
        val gates = mutableMapOf<String, CompletableDeferred<List<UserSummary>>>()
        override suspend fun search(query: String): List<UserSummary> =
            gates.getOrPut(query) { CompletableDeferred() }.await()
    }

    private object NoHaptic : HapticFeedback {
        override fun success() {}
        override fun error() {}
        override fun warning() {}
        override fun selection() {}
    }

    private class Online : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun slowResponseForAnOlderQueryDoesNotOverwriteTheLatest() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val repo = GatedSearchRepo()
        val vm = CheckInViewModel(1, repo, ScanQueue(repo, Online(), backgroundScope), NoHaptic)

        vm.onQueryChange("je")
        vm.onQueryChange("jea")

        // The latest query answers first, then the stale one comes back.
        repo.gates.getValue("jea").complete(listOf(UserSummary(2, "Jean")))
        advanceUntilIdle()
        repo.gates.getValue("je").complete(listOf(UserSummary(1, "Jérémie")))
        advanceUntilIdle()

        assertEquals(listOf("Jean"), vm.state.value.results.map { it.name })
        assertFalse(vm.state.value.searching)
    }

    @Test
    fun clearingTheQueryDropsAnInFlightSearch() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val repo = GatedSearchRepo()
        val vm = CheckInViewModel(1, repo, ScanQueue(repo, Online(), backgroundScope), NoHaptic)

        vm.onQueryChange("je")
        vm.onQueryClear()
        repo.gates.getValue("je").complete(listOf(UserSummary(1, "Jérémie")))
        advanceUntilIdle()

        assertEquals(emptyList(), vm.state.value.results)
    }
}
