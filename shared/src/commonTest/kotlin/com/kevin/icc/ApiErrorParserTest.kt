package com.kevin.icc

import com.kevin.icc.data.api.parseApiError
import com.kevin.icc.domain.model.ApiError
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiErrorParserTest {

    @Test
    fun parsesFlatAuthError() {
        val error = parseApiError("""{"code":401,"message":"JWT Token not found"}""", 401)
        assertEquals(401, error.code)
        assertEquals("JWT Token not found", error.message)
        assertEquals(ApiError.Kind.Unauthorized, error.kind)
    }

    @Test
    fun parsesEnvelopedApplicationError() {
        val error = parseApiError("""{"error":{"code":403,"message":"Accès refusé."}}""", 403)
        assertEquals(403, error.code)
        assertEquals("Accès refusé.", error.message)
        assertEquals(ApiError.Kind.Forbidden, error.kind)
    }

    @Test
    fun parsesNotFoundEnvelope() {
        val error = parseApiError("""{"error":{"code":404,"message":"Service introuvable."}}""", 404)
        assertEquals(ApiError.Kind.NotFound, error.kind)
        assertEquals("Service introuvable.", error.message)
    }

    @Test
    fun fallsBackToStatusCodeOnEmptyBody() {
        val error = parseApiError("", 500)
        assertEquals(500, error.code)
        assertEquals(ApiError.Kind.Server, error.kind)
    }
}
