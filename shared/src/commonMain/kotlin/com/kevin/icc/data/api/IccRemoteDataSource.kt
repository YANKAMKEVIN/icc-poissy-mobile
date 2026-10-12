package com.kevin.icc.data.api

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.AuthTokens
import com.kevin.icc.domain.model.CountResponse
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.LinkResult
import com.kevin.icc.domain.model.Me
import com.kevin.icc.domain.model.Monitoring
import com.kevin.icc.domain.model.ScanResult
import com.kevin.icc.domain.model.ServicesResponse
import com.kevin.icc.domain.model.ShuttleConfig
import com.kevin.icc.domain.model.ShuttleFeed
import com.kevin.icc.domain.model.ShuttleStatus
import com.kevin.icc.domain.model.UserSummary
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.auth.AuthCircuitBreaker
import io.ktor.client.plugins.auth.clearAuthTokens
import io.ktor.client.request.delete
import io.ktor.client.request.forms.formData
import io.ktor.client.request.forms.submitFormWithBinaryData
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject

/** Typed access to every ICC endpoint. All failures surface as [IccApiException]. */
class IccRemoteDataSource(
    private val client: HttpClient,
    private val errorBus: GlobalErrorBus
) {

    // ---- Auth ----
    suspend fun login(login: String, password: String): AuthTokens = call {
        client.post(IccApiRoutes.LOGIN) {
            // Public route: never attach a (possibly stale) bearer, and a 401 here means bad
            // credentials, not an expired session — don't try to refresh.
            attributes.put(AuthCircuitBreaker, Unit)
            setBody(LoginRequest(login, password))
        }.body()
    }

    /**
     * POST /auth/logout — revokes this refresh token server-side (204, also for unknown tokens).
     * Sent WITHOUT Authorization: an expired Bearer (common at logout time) would be rejected by
     * the JWT firewall before the controller, and the refresh token would survive 30 days.
     */
    suspend fun logout(refreshToken: String) {
        call {
            client.post(IccApiRoutes.LOGOUT) {
                attributes.put(AuthCircuitBreaker, Unit)
                setBody(RefreshRequest(refreshToken))
            }
        }
    }

    /** Drops the bearer tokens cached by the Ktor Auth plugin (logout / new login). */
    fun clearAuthCache() = client.clearAuthTokens()

    suspend fun getMe(): Me = call { client.get(IccApiRoutes.ME).body() }

    suspend fun updateMe(req: UpdateMeRequest): com.kevin.icc.domain.model.User = call {
        client.patch(IccApiRoutes.ME) { setBody(req) }.body<UserEnvelope>().user
    }

    /** POST /me/avatar — multipart field name is "avatar"; returns the updated user. */
    suspend fun uploadAvatar(bytes: ByteArray, filename: String, mime: String): com.kevin.icc.domain.model.User = call {
        client.submitFormWithBinaryData(
            url = IccApiRoutes.ME_AVATAR,
            formData = formData {
                append("avatar", bytes, io.ktor.http.Headers.build {
                    append(io.ktor.http.HttpHeaders.ContentType, mime)
                    append(io.ktor.http.HttpHeaders.ContentDisposition, "filename=\"$filename\"")
                })
            }
        ).body<UserEnvelope>().user
    }

    /** DELETE /me/avatar — returns { ok: true }. */
    suspend fun deleteAvatar(): OkResponse = call { client.delete(IccApiRoutes.ME_AVATAR).body() }

    /** POST /me/password — returns a fresh token pair (all sessions are revoked). Throws on 400/403. */
    suspend fun changePassword(currentPassword: String, newPassword: String): ChangePasswordResponse = call {
        client.post(IccApiRoutes.ME_PASSWORD) { setBody(ChangePasswordRequest(currentPassword, newPassword)) }.body()
    }

    // ---- Navette ----
    suspend fun navetteConfig(): ShuttleConfig = call { client.get(IccApiRoutes.NAVETTE_CONFIG).body() }

    suspend fun navetteStatus(): ShuttleFeed = call { client.get(IccApiRoutes.NAVETTE_STATUS).body() }

    suspend fun navetteMe(): ShuttleStatus = call { client.get(IccApiRoutes.NAVETTE_ME).body() }

    suspend fun navetteActive(): JsonObject = call { client.get(IccApiRoutes.NAVETTE_ACTIVE).body() }

    suspend fun sendPosition(req: PositionRequest): ShuttleStatus = call {
        client.post(IccApiRoutes.NAVETTE_POSITION) { setBody(req) }.body()
    }

    suspend fun stopShuttle(): OkResponse = call {
        client.post(IccApiRoutes.NAVETTE_STOP).body()
    }

    // ---- Affluence ----
    suspend fun services(): ServicesResponse = call { client.get(IccApiRoutes.SERVICES).body() }

    suspend fun attendanceStats(): com.kevin.icc.domain.model.AttendanceStatsResponse =
        call { client.get(IccApiRoutes.STATS_ATTENDANCE).body() }

    suspend fun scan(token: String, serviceId: Int): ScanResult = call {
        client.post(IccApiRoutes.ATTENDANCE_SCAN) { setBody(ScanRequest(token, serviceId)) }.body()
    }

    suspend fun search(query: String): List<UserSummary> = call {
        client.post(IccApiRoutes.ATTENDANCE_SEARCH) { setBody(SearchRequest(query)) }.body()
    }

    suspend fun manual(userId: Int, serviceId: Int): ScanResult = call {
        client.post(IccApiRoutes.ATTENDANCE_MANUAL) { setBody(ManualRequest(userId, serviceId)) }.body()
    }

    suspend fun guest(req: GuestRequest): ScanResult = call {
        client.post(IccApiRoutes.ATTENDANCE_GUEST) { setBody(req) }.body()
    }

    suspend fun child(serviceId: Int): ScanResult = call {
        client.post(IccApiRoutes.ATTENDANCE_CHILD) { setBody(ChildRequest(serviceId)) }.body()
    }

    suspend fun count(serviceId: Int): CountResponse = call {
        client.get(IccApiRoutes.attendanceCount(serviceId)).body()
    }

    suspend fun monitoring(serviceId: Int): Monitoring = call {
        client.get(IccApiRoutes.attendanceMonitoring(serviceId)).body()
    }

    suspend fun timeline(serviceId: Int): com.kevin.icc.domain.model.TimelineResponse = call {
        client.get(IccApiRoutes.attendanceTimeline(serviceId)).body()
    }

    suspend fun link(id: Int, userId: Int): LinkResult = call {
        client.post(IccApiRoutes.attendanceLink(id, userId)).body()
    }

    suspend fun delete(id: Int): OkResponse = call {
        client.delete(IccApiRoutes.attendanceDelete(id)).body()
    }

    /**
     * Runs a call, converting Ktor/HTTP/network failures into a unified [IccApiException].
     * Also broadcasts session-expiry (401) and maintenance (503) to the [GlobalErrorBus]
     * so the app shell can react (redirect to login / show a notice).
     */
    private suspend inline fun <T> call(block: () -> T): T =
        try {
            block()
        } catch (e: ResponseException) {
            val body = runCatching { e.response.bodyAsText() }.getOrDefault("")
            val retryAfter = e.response.headers[io.ktor.http.HttpHeaders.RetryAfter]?.trim()?.toIntOrNull()
            val error = parseApiError(body, e.response.status.value, retryAfter)
            if (error.kind == ApiError.Kind.Unauthorized || error.code == 503) errorBus.emit(error)
            throw IccApiException(error)
        } catch (e: kotlinx.serialization.SerializationException) {
            throw IccApiException(ApiError(null, e.message, ApiError.Kind.Server))
        } catch (e: io.ktor.serialization.ContentConvertException) {
            // Ktor 3 wraps body-decoding failures: the server answered, the payload is unexpected.
            // Must not look like "offline" (ScanQueue would re-queue an already-recorded scan).
            throw IccApiException(ApiError(null, e.message, ApiError.Kind.Server))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw IccApiException(ApiError(code = null, message = e.message, kind = ApiError.Kind.Network))
        }
}
