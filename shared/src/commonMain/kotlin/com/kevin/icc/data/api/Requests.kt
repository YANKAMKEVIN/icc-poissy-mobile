package com.kevin.icc.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val login: String, val password: String)

@Serializable
data class RefreshRequest(@SerialName("refresh_token") val refreshToken: String)

@Serializable
data class PositionRequest(
    val lat: Double,
    val lng: Double,
    val stationId: Int? = null,
    /** Fix precision in meters: the server ignores fixes worse than 100 m for its detection. */
    val accuracy: Float? = null
    // phase / direction are no longer sent: the server computes them (28/10/2026).
)

@Serializable
data class ScanRequest(val token: String, val serviceId: Int)

@Serializable
data class SearchRequest(val q: String)

@Serializable
data class ManualRequest(val userId: Int, val serviceId: Int)

@Serializable
data class GuestRequest(
    val serviceId: Int,
    val firstname: String? = null,
    val lastname: String? = null,
    val gender: String? = null,
    val firstVisit: Boolean = false
)

@Serializable
data class ChildRequest(val serviceId: Int)

@Serializable
data class OkResponse(val ok: Boolean = false)

/** Partial profile update (PATCH /me). Null fields are omitted (explicitNulls=false). */
@Serializable
data class UpdateMeRequest(
    val firstname: String? = null,
    val lastname: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val gender: String? = null
)

/** PATCH /me and the avatar endpoints all return { "user": User }. */
@Serializable
data class UserEnvelope(val user: com.kevin.icc.domain.model.User)

/** POST /me/password (camelCase fields, confirmed against the backend). */
@Serializable
data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

/**
 * POST /me/password response. The server revokes every refresh token of the member (the caller's
 * included) and returns a fresh pair, which must be stored or the app is logged out within an hour.
 */
@Serializable
data class ChangePasswordResponse(
    val ok: Boolean = false,
    val token: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null
)
