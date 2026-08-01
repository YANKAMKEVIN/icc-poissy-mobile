package com.kevin.icc.core.session

import com.kevin.icc.data.api.TokenProvider
import com.kevin.icc.domain.model.AuthTokens

/** Wires the Ktor Auth plugin to [SessionStore]. Refresh lives in the HTTP layer. */
class RealTokenProvider(
    private val sessionStore: SessionStore
) : TokenProvider {

    override suspend fun getAccessToken(): String? = sessionStore.accessToken

    override suspend fun getRefreshToken(): String? = sessionStore.refreshToken

    override suspend fun updateTokens(accessToken: String, refreshToken: String) {
        sessionStore.updateTokens(AuthTokens(token = accessToken, refreshToken = refreshToken))
    }

    override suspend fun clearTokens() {
        sessionStore.clear()
    }
}
