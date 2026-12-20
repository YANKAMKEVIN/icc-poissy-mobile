package com.kevin.icc.data.api

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.session.PersistedSession
import com.kevin.icc.core.session.RealTokenProvider
import com.kevin.icc.core.session.SessionPersistence
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.core.util.isoNowSeconds
import com.kevin.icc.core.util.newIdempotencyKey
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Checks the app against the answers of the back-end (artifact of 20/12/2026): new token pair on
 * password change, server logout, rate limit, idempotency key, scan time, attendance list.
 */
class BackendAnswerTest {

    private class FakePersistence : SessionPersistence {
        var session: PersistedSession? = null
        override fun load() = session
        override fun save(session: PersistedSession) { this.session = session }
        override fun clear() { session = null }
    }

    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun bodyOf(request: HttpRequestData): String = when (val body = request.body) {
        is TextContent -> body.text
        is ByteArrayContent -> body.bytes().decodeToString()
        else -> ""
    }

    /** Answers login and /me like a signed-in member; [extra] handles the other paths. */
    private fun MockRequestHandleScope.signedInDefaults(
        path: String,
        extra: (String) -> io.ktor.client.engine.mock.HttpResponseData?
    ): io.ktor.client.engine.mock.HttpResponseData {
        extra(path)?.let { return it }
        return when (path) {
            IccApiRoutes.LOGIN -> respond("""{"token":"access-a","refresh_token":"refresh-a"}""", headers = json)
            IccApiRoutes.ME -> respond("""{"user":{"id":1,"username":"x"}}""", headers = json)
            else -> respond("{}", headers = json)
        }
    }

    private fun setup(engine: MockEngine): Triple<SessionStore, IccRemoteDataSource, AuthRepository> {
        val store = SessionStore(FakePersistence())
        val client = createIccHttpClient(
            baseUrl = "https://api.test",
            tokenProvider = RealTokenProvider(store),
            errorBus = GlobalErrorBus(),
            engine = engine
        )
        val remote = IccRemoteDataSource(client, GlobalErrorBus())
        return Triple(store, remote, AuthRepository(remote, store))
    }

    @Test
    fun changingPasswordKeepsTheNewTokenPair() = runTest {
        val seen = mutableListOf<Pair<String, String?>>()
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seen += path to request.headers[HttpHeaders.Authorization]
            signedInDefaults(path) {
                if (it == IccApiRoutes.ME_PASSWORD) respond(
                    """{"ok":true,"token":"access-2","refresh_token":"refresh-2"}""", headers = json
                ) else null
            }
        }
        val (store, _, auth) = setup(engine)
        auth.login("alice", "pw")

        auth.changePassword("old", "NouveauMotDePasse1!")

        assertEquals("access-2", store.accessToken)
        assertEquals("refresh-2", store.refreshToken)
        auth.refreshMe()
        assertEquals("Bearer access-2", seen.last { it.first == IccApiRoutes.ME }.second)
    }

    @Test
    fun logoutSendsTheRefreshTokenWithoutAuthorizationAndClearsTheSession() = runTest {
        var logoutBody: String? = null
        var logoutAuth: String? = "unset"
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            if (path == IccApiRoutes.LOGOUT) {
                logoutBody = bodyOf(request)
                logoutAuth = request.headers[HttpHeaders.Authorization]
                respond("", status = HttpStatusCode.NoContent)
            } else {
                signedInDefaults(path) { null }
            }
        }
        val (store, _, auth) = setup(engine)
        auth.login("alice", "pw")

        auth.logout()

        assertNull(store.current)
        assertTrue(logoutBody!!.contains("refresh-a"), "refresh token sent: $logoutBody")
        assertNull(logoutAuth, "no Authorization header on logout")
    }

    @Test
    fun logoutStillClearsTheSessionWhenTheServerIsUnreachable() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            if (path == IccApiRoutes.LOGOUT) respond("", status = HttpStatusCode.InternalServerError)
            else signedInDefaults(path) { null }
        }
        val (store, _, auth) = setup(engine)
        auth.login("alice", "pw")

        auth.logout()

        assertNull(store.current)
    }

    @Test
    fun guestCheckInSendsIdempotencyKeyAndScanTime() = runTest {
        var key: String? = null
        var body = ""
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            if (path == IccApiRoutes.ATTENDANCE_GUEST) {
                key = request.headers[IDEMPOTENCY_HEADER]
                body = bodyOf(request)
                respond("""{"status":"ok","user":"Jean Dupont","attendanceId":7,"scannedAt":"2026-12-20T07:00:00Z"}""", headers = json)
            } else signedInDefaults(path) { null }
        }
        val (_, remote, auth) = setup(engine)
        auth.login("alice", "pw")
        val attendance = AttendanceRepository(remote)

        val result = attendance.checkInGuest(3, "Jean", "Dupont", null, false, scannedAt = "2026-12-20T07:00:00Z", idempotencyKey = "abcdef12345678")

        assertEquals("abcdef12345678", key)
        assertTrue(body.contains("\"scannedAt\":\"2026-12-20T07:00:00Z\""), body)
        assertEquals(7, result.attendanceId)
    }

    @Test
    fun manualScanSendsTheScanTimeOfAReplay() = runTest {
        var body = ""
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            if (path == IccApiRoutes.ATTENDANCE_SCAN) {
                body = bodyOf(request)
                respond("""{"status":"ok","user":"Jean"}""", headers = json)
            } else signedInDefaults(path) { null }
        }
        val (_, remote, auth) = setup(engine)
        auth.login("alice", "pw")

        AttendanceRepository(remote).scan("badge", 3, "2026-12-20T06:00:00Z")

        assertTrue(body.contains("\"scannedAt\":\"2026-12-20T06:00:00Z\""), body)
    }

    @Test
    fun attendanceListParsesEveryEntry() = runTest {
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            if (path == IccApiRoutes.attendanceList(3)) respond(
                """[{"id":48213,"name":"Jean DUPONT","time":"09:05","type":"member"},{"id":48214,"name":"Enfant (-12 ans)","time":null,"type":"child"}]""",
                headers = json
            ) else signedInDefaults(path) { null }
        }
        val (_, remote, auth) = setup(engine)
        auth.login("alice", "pw")

        val entries = remote.attendanceList(3)

        assertEquals(2, entries.size)
        assertEquals(48213, entries[0].id)
        assertEquals("09:05", entries[0].time)
        assertNull(entries[1].time)
        assertEquals("child", entries[1].type)
    }

    @Test
    fun tooManyAttemptsIsARateLimitWithTheServerMessage() = runTest {
        val engine = MockEngine { request ->
            respond(
                """{"error":{"code":429,"message":"Trop de tentatives de connexion."}}""",
                status = HttpStatusCode.TooManyRequests,
                headers = io.ktor.http.Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                    append(HttpHeaders.RetryAfter, "120")
                }
            )
        }
        val (_, remote, _) = setup(engine)

        val apiError = try {
            remote.login("alice", "pw")
            error("login should be refused")
        } catch (e: IccApiException) {
            e.error
        }

        assertEquals(ApiError.Kind.RateLimited, apiError.kind)
        assertEquals(120, apiError.retryAfterSeconds)
        assertEquals("Trop de tentatives de connexion.", apiError.userMessage())
    }

    @Test
    fun rateLimitWithoutMessageSaysWhenToRetry() {
        val error = parseApiError(body = "", statusCode = 429, retryAfterSeconds = 30)
        assertEquals("Trop de tentatives. Réessayez dans 30 s.", error.userMessage())
    }

    @Test
    fun idempotencyKeysFitTheServerRuleAndDiffer() {
        val a = newIdempotencyKey(Random(1))
        val b = newIdempotencyKey(Random(2))
        assertEquals(32, a.length)
        assertTrue(a.all { it in "0123456789abcdef" })
        assertTrue(a != b)
    }

    @Test
    fun scanTimeIsIsoUtcWithoutFractions() {
        assertTrue(Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}Z""").matches(isoNowSeconds()), isoNowSeconds())
    }

    @Test
    fun pendingScanWrittenBeforeThisVersionStillLoads() {
        val scan = defaultJson.decodeFromString(com.kevin.icc.data.offline.PendingScan.serializer(), """{"token":"t","serviceId":2}""")
        assertNull(scan.scannedAt)
        assertEquals(2, scan.serviceId)
    }
}
