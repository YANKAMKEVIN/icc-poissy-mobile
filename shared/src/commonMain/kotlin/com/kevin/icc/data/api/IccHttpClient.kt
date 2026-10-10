package com.kevin.icc.data.api

import com.kevin.icc.core.error.GlobalErrorBus
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.call.body
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Builds the shared Ktor client. Token refresh lives in the Auth/bearer plugin (HTTP layer),
 * mirroring the backend's TokenProvider approach.
 */
fun createIccHttpClient(
    baseUrl: String,
    tokenProvider: TokenProvider,
    errorBus: GlobalErrorBus,
    json: Json = defaultJson,
    // Injectable for tests (MockEngine); null = the platform engine.
    engine: HttpClientEngine? = null
): HttpClient = if (engine != null) HttpClient(engine) { configure(baseUrl, tokenProvider, errorBus, json) }
else HttpClient { configure(baseUrl, tokenProvider, errorBus, json) }

private fun HttpClientConfig<*>.configure(
    baseUrl: String,
    tokenProvider: TokenProvider,
    errorBus: GlobalErrorBus,
    json: Json
) {
    expectSuccess = true

    install(ContentNegotiation) { json(json) }

    install(HttpTimeout) {
        requestTimeoutMillis = 20_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 20_000
    }

    // Dev builds only (the logger is a no-op in prod anyway, but skip building the lines).
    if (com.kevin.icc.core.platform.AppBuildConfig.isDevEnvironment) install(Logging) {
        level = LogLevel.INFO
        logger = object : Logger {
            // Never log Authorization headers / token payloads.
            override fun log(message: String) {
                if (message.contains("Authorization", ignoreCase = true)) return
                Napier.d(message, tag = "IccHttp")
            }
        }
    }

    install(Auth) {
        bearer {
            loadTokens {
                val access = tokenProvider.getAccessToken()
                val refresh = tokenProvider.getRefreshToken()
                if (access != null && refresh != null) BearerTokens(access, refresh) else null
            }
            refreshTokens {
                val currentRefresh = tokenProvider.getRefreshToken() ?: return@refreshTokens null
                val tokens: com.kevin.icc.domain.model.AuthTokens = try {
                    client.post {
                        // `client` is the SAME client (Auth plugin included). Without this marker a
                        // 401 on /auth/refresh re-enters the plugin and asks for a nested refresh,
                        // which waits forever on the refresh mutex this call already holds: every
                        // request then hangs ("home loads but nothing works").
                        markAsRefreshTokenRequest()
                        url("$baseUrl${IccApiRoutes.REFRESH}")
                        contentType(ContentType.Application.Json)
                        setBody(RefreshRequest(currentRefresh))
                    }.body()
                } catch (e: ResponseException) {
                    // The backend rejected the refresh token (expired / already rotated):
                    // the session is over, route to login.
                    Napier.w("Refresh rejected (${e.response.status}), clearing session", e, tag = "IccHttp")
                    tokenProvider.clearTokens()
                    errorBus.emit(com.kevin.icc.domain.model.ApiError(
                        code = 401,
                        message = "Session expirée",
                        kind = com.kevin.icc.domain.model.ApiError.Kind.Unauthorized
                    ))
                    return@refreshTokens null
                }
                // Any other failure (network, timeout, cancellation) propagates: the original
                // request fails as a network error and the session is kept for a later retry.
                tokenProvider.updateTokens(tokens.token, tokens.refreshToken)
                BearerTokens(tokens.token, tokens.refreshToken)
            }
            // The backend rotates the refresh token on every refresh: never abandon a refresh
            // mid-flight (screen closed, startup timeout) or the new pair is lost and the old
            // refresh token is already dead.
            nonCancellableRefresh = true
            // Attach the token from the first request rather than waiting for a 401 challenge.
            sendWithoutRequest { true }
        }
    }

    defaultRequest {
        url(baseUrl)
        contentType(ContentType.Application.Json)
    }
}

val defaultJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}
