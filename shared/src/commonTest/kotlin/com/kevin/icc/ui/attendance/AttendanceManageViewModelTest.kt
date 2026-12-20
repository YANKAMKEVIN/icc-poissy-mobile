package com.kevin.icc.ui.attendance

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.AttendanceEntry
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.ui.components.UiState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class AttendanceManageViewModelTest {

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Keeps an in-memory list of attendances; deleting removes the row, like the server does. */
    private class FakeAttendance(var rows: MutableList<AttendanceEntry>) : AttendanceRepository(
        IccRemoteDataSource(HttpClient(MockEngine { respond("", io.ktor.http.HttpStatusCode.OK) }), GlobalErrorBus())
    ) {
        var failDelete = false
        override suspend fun attendanceList(serviceId: Int): List<AttendanceEntry> = rows.toList()
        override suspend fun deleteAttendance(attendanceId: Int): com.kevin.icc.data.api.OkResponse {
            if (failDelete) throw IccApiException(ApiError(403, "Accès refusé", ApiError.Kind.Forbidden))
            rows.removeAll { it.id == attendanceId }
            return com.kevin.icc.data.api.OkResponse(ok = true)
        }
    }

    private val jean = AttendanceEntry(id = 1, name = "Jean", time = "09:05", type = "member")
    private val enfant = AttendanceEntry(id = 2, name = "Enfant (-12 ans)", time = null, type = "child")

    @Test
    fun cancelRemovesTheRowAndKeepsTheOthers() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeAttendance(mutableListOf(jean, enfant))
        val vm = AttendanceManageViewModel(serviceId = 3, attendance = repo)
        advanceUntilIdle()

        vm.cancel(jean)
        advanceUntilIdle()

        assertEquals(listOf(enfant), (vm.state.value as UiState.Content).data)
    }

    @Test
    fun cancellingTheLastPersonShowsTheEmptyState() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeAttendance(mutableListOf(jean))
        val vm = AttendanceManageViewModel(serviceId = 3, attendance = repo)
        advanceUntilIdle()

        vm.cancel(jean)
        advanceUntilIdle()

        assertIs<UiState.Empty>(vm.state.value)
    }

    @Test
    fun aRefusedCancelKeepsTheRowAndShowsTheServerMessage() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = FakeAttendance(mutableListOf(jean)).apply { failDelete = true }
        val vm = AttendanceManageViewModel(serviceId = 3, attendance = repo)
        advanceUntilIdle()

        vm.cancel(jean)
        advanceUntilIdle()

        assertEquals(listOf(jean), (vm.state.value as UiState.Content).data)
        assertEquals("Accès refusé", vm.error.value)
    }
}
