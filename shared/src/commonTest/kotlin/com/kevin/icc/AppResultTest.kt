package com.kevin.icc

import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.AppResult
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.map
import com.kevin.icc.domain.model.recover
import com.kevin.icc.domain.model.getOrThrow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AppResultTest {

    @Test
    fun testSuccessMapping() {
        val success = AppResult.Success(10)
        val mapped = success.map { it * 2 }
        assertEquals(AppResult.Success(20), mapped)
    }

    @Test
    fun testErrorPropagation() {
        val error = AppResult.Error(ApiError(404, "Not found", ApiError.Kind.NotFound))
        val mapped = error.map { "ignored" }
        assertEquals(error, mapped)
    }

    @Test
    fun testRecovery() {
        val error = AppResult.Error(ApiError(500, "Error", ApiError.Kind.Server))
        val recovered = error.recover { AppResult.Success("fallback") }
        assertEquals(AppResult.Success("fallback"), recovered)
    }

    @Test
    fun testGetOrThrow() {
        val success = AppResult.Success("data")
        assertEquals("data", success.getOrThrow())

        val error = ApiError(401, "Unauthorized", ApiError.Kind.Unauthorized)
        assertFailsWith<IccApiException> {
            AppResult.Error(error).getOrThrow()
        }
    }
}
