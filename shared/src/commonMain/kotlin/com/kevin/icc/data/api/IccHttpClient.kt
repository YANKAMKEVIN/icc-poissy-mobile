package com.kevin.icc.data.api

import com.kevin.icc.core.error.GlobalErrorBus
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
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
    /** Override the platform engine (tests use a MockEngine). */
    engine: HttpClientEngine? = null
): HttpClient {
    val config: HttpClientConfig<*>.() -> Unit = {
        expectSuccess = true

        install(ContentNegotiation) { json(json) }

        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 20_000
        }

        install(Logging) {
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
                    try {
                        // `client` here is the plugin-provided client that won't re-trigger auth,
                        // so no explicit markAsRefreshTokenRequest() is needed.
                        val tokens: com.kevin.icc.domain.model.AuthTokens = client.post {
                            url("$baseUrl${IccApiRoutes.REFRESH}")
                            contentType(ContentType.Application.Json)
                            setBody(RefreshRequest(currentRefresh))
                        }.body()
                        tokenProvider.updateTokens(tokens.token, tokens.refreshToken)
                        BearerTokens(tokens.token, tokens.refreshToken)
                    } catch (t: Throwable) {
                        Napier.w("Refresh failed, clearing session", t, tag = "IccHttp")
                        tokenProvider.clearTokens()
                        // Emit 401 to GlobalErrorBus so the UI can redirect to login.
                        // Using emit() instead of tryEmit() as we are in a suspend block.
                        errorBus.emit(com.kevin.icc.domain.model.ApiError(
                            code = 401,
                            message = "Session expirée",
                            kind = com.kevin.icc.domain.model.ApiError.Kind.Unauthorized
                        ))
                        null
                    }
                }
                // Attach the token from the first request rather than waiting for a 401 challenge.
                sendWithoutRequest { true }
            }
        }

        defaultRequest {
            url(baseUrl)
            contentType(ContentType.Application.Json)
        }
    }
    return if (engine != null) HttpClient(engine, config) else HttpClient(config)
}

val defaultJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    isLenient = true
}
