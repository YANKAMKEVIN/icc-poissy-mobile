package com.kevin.icc.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Access + refresh token pair returned by /auth/login and /auth/refresh. */
@Serializable
data class AuthTokens(
    val token: String,
    @SerialName("refresh_token") val refreshToken: String
)

/** A restored/authenticated session: the signed-in user plus their live tokens. */
data class AuthSession(
    val user: User,
    val permissions: List<String>,
    val capabilities: Capabilities,
    val tokens: AuthTokens
)
