package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ScanResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModelChildUndoTest {

    /** Every -12 ans POST waits for its own gate (in call order). */
    private class GatedChildRepo : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), GlobalErrorBus())
    ) {
        val gates = mutableListOf<CompletableDeferred<Unit>>()
        var sent = 0
        override suspend fun checkInChild(serviceId: Int, scannedAt: String, idempotencyKey: String): ScanResult {
            val gate = CompletableDeferred<Unit>().also { gates += it }
            gate.await()
            sent++
            return ScanResult(status = "ok")
        }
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

    private val window = 4_000L

    @Test
    fun commitsAnsweringOutOfOrderDoNotLeaveASentAddUndoable() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = GatedChildRepo()
        val vm = CheckInViewModel(1, repo, ScanQueue(repo, Online(), backgroundScope), NoHaptic)
        runCurrent()

        vm.checkInChild()                          // #1
        advanceTimeBy(window + 1); runCurrent()    // #1 is being sent (slow)
        vm.checkInChild()                          // #2
        advanceTimeBy(window + 1); runCurrent()    // #2 is being sent
        repo.gates[1].complete(Unit); runCurrent() // #2 answers before #1

        // Both adds left their undo window: nothing may be undone, and the count shows both.
        assertFalse(vm.state.value.canUndoChild)
        vm.undoLastChild()
        runCurrent()
        assertEquals(2, vm.state.value.count)

        repo.gates[0].complete(Unit)
        advanceUntilIdle()
        assertEquals(2, repo.sent)
        assertEquals(2, vm.state.value.count)
    }

    @Test
    fun undoStillCancelsTheAddWithinItsWindow() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = GatedChildRepo()
        val vm = CheckInViewModel(1, repo, ScanQueue(repo, Online(), backgroundScope), NoHaptic)
        runCurrent()

        vm.checkInChild()
        advanceTimeBy(window + 1); runCurrent()    // #1 in flight
        vm.checkInChild()                          // #2 within its window
        assertTrue(vm.state.value.canUndoChild)
        vm.undoLastChild()
        repo.gates[0].complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repo.gates.size, "#2 was undone and must never be sent")
        assertEquals(1, vm.state.value.count)
    }

    @Test
    fun anAddAlreadyBeingSentCannotBeUndone() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = GatedChildRepo()
        val vm = CheckInViewModel(1, repo, ScanQueue(repo, Online(), backgroundScope), NoHaptic)
        runCurrent()

        vm.checkInChild()
        advanceTimeBy(window + 1); runCurrent()  // POST in flight
        assertFalse(vm.state.value.canUndoChild)
        vm.undoLastChild()                         // must be a no-op
        repo.gates[0].complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repo.sent)
        assertEquals(1, vm.state.value.count)
    }
}
