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
    val phase: String? = null,
    val direction: String? = null
)

/** scannedAt: ISO 8601 with offset, the real time of the scan (replays keep their original time). */
@Serializable
data class ScanRequest(val token: String, val serviceId: Int, val scannedAt: String? = null)

@Serializable
data class SearchRequest(val q: String)

@Serializable
data class ManualRequest(val userId: Int, val serviceId: Int, val scannedAt: String? = null)

@Serializable
data class GuestRequest(
    val serviceId: Int,
    val firstname: String? = null,
    val lastname: String? = null,
    val gender: String? = null,
    val firstVisit: Boolean = false,
    val scannedAt: String? = null
)

@Serializable
data class ChildRequest(val serviceId: Int, val scannedAt: String? = null)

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
