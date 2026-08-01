package com.kevin.icc

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.domain.model.ApiError
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GlobalErrorBusTest {

    @Test
    fun testErrorBroadcast() = runTest {
        val bus = GlobalErrorBus()
        val expectedError = ApiError(401, "Auth failed", ApiError.Kind.Unauthorized)

        // The bus has replay = 0, so subscribe BEFORE emitting, otherwise the value is missed.
        val received = async { bus.errors.first() }
        testScheduler.runCurrent() // let the collector subscribe
        bus.tryEmit(expectedError)

        assertEquals(expectedError, received.await())
    }
}
