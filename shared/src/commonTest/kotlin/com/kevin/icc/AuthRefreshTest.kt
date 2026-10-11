package com.kevin.icc

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.session.PersistedSession
import com.kevin.icc.core.session.RealTokenProvider
import com.kevin.icc.core.session.SessionPersistence
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.data.api.IccApiRoutes
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.api.createIccHttpClient
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.AuthTokens
import com.kevin.icc.domain.model.Capabilities
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.User
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * End-to-end tests of the token refresh flow (Ktor Auth plugin + SessionStore) against a fake
 * backend that rotates refresh tokens like the real one: a refresh token is single-use.
 */
class AuthRefreshTest {

    private class MemoryPersistence : SessionPersistence {
        var stored: PersistedSession? = null
        override fun load() = stored
        override fun save(session: PersistedSession) { stored = session }
        override fun clear() { stored = null }
    }

    /** Fake ICC backend. Access/refresh tokens are opaque strings tracked in sets. */
    private class FakeBackend {
        val validAccess = mutableSetOf<String>()
        val validRefresh = mutableSetOf<String>()
        val users = mutableMapOf<String, String>() // access token -> username
        var refreshCalls = 0
        var refreshNetworkDown = false
        val loginAuthHeaders = mutableListOf<String?>()
        val logoutCalls = mutableListOf<Pair<String?, String>>() // (Authorization, body)
        var loginRateLimited = false
        var passwordReturnsRefreshOnly = false
        private var seq = 0

        fun issue(username: String): AuthTokens {
            seq++
            val tokens = AuthTokens("access-$username-$seq", "refresh-$username-$seq")
            validAccess += tokens.token
            validRefresh += tokens.refreshToken
            users[tokens.token] = username
            refreshOwner[tokens.refreshToken] = username
            return tokens
        }

        val refreshOwner = mutableMapOf<String, String>()

        @OptIn(InternalAPI::class)
        fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
            val path = request.url.encodedPath
            val body = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString().orEmpty()
            val bearer = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")
            return when (path) {
                IccApiRoutes.LOGIN -> {
                    loginAuthHeaders += request.headers[HttpHeaders.Authorization]
                    if (loginRateLimited) return respond(
                        """{"code":429,"message":"Trop de tentatives de connexion. Réessayez dans 15 minutes."}""",
                        HttpStatusCode.TooManyRequests,
                        headersOf(HttpHeaders.ContentType to listOf("application/json"), HttpHeaders.RetryAfter to listOf("900"))
                    )
                    // Like Symfony's JWT firewall: a stale Bearer on a public route is rejected.
                    if (bearer != null && bearer !in validAccess) return unauthorized()
                    if ("\"password\":\"good\"" !in body) return unauthorized()
                    val user = Regex("\"login\":\"([^\"]+)\"").find(body)!!.groupValues[1]
                    json(issue(user).toJson())
                }
                IccApiRoutes.REFRESH -> {
                    refreshCalls++
                    if (refreshNetworkDown) throw RuntimeException("network down")
                    val rt = Regex("\"refresh_token\":\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                    if (rt == null || !validRefresh.remove(rt)) return unauthorized()
                    json(issue(refreshOwner.getValue(rt)).toJson())
                }
                IccApiRoutes.LOGOUT -> {
                    logoutCalls += request.headers[HttpHeaders.Authorization] to body
                    val rt = Regex("\"refresh_token\":\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                    if (rt != null) validRefresh.remove(rt)
                    respond("", HttpStatusCode.NoContent)
                }
                IccApiRoutes.ME_PASSWORD -> {
                    if (bearer == null || bearer !in validAccess) return unauthorized()
                    val user = users.getValue(bearer)
                    // All sessions of the member are revoked; a fresh pair is returned.
                    validRefresh.removeAll { refreshOwner[it] == user }
                    validAccess.removeAll { users[it] == user }
                    val t = issue(user)
                    if (passwordReturnsRefreshOnly) {
                        validAccess.remove(t.token)
                        json("""{"ok":true,"refresh_token":"${t.refreshToken}"}""")
                    } else {
                        json("""{"ok":true,"token":"${t.token}","refresh_token":"${t.refreshToken}"}""")
                    }
                }
                IccApiRoutes.ME -> {
                    if (bearer == null || bearer !in validAccess) return unauthorized()
                    json("""{"user":{"id":1,"username":"${users.getValue(bearer)}"}}""")
                }
                else -> error("unexpected $path")
            }
        }

        private fun AuthTokens.toJson() = """{"token":"$token","refresh_token":"$refreshToken"}"""

        private fun MockRequestHandleScope.json(s: String) =
            respond(s, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))

        private fun MockRequestHandleScope.unauthorized() = respond(
            """{"code":401,"message":"Invalid JWT Token"}""",
            HttpStatusCode.Unauthorized,
            headersOf(HttpHeaders.ContentType, "application/json")
        )
    }

    private class Harness {
        val backend = FakeBackend()
        val persistence = MemoryPersistence()
        val store = SessionStore(persistence)
        val bus = GlobalErrorBus()
        val client = createIccHttpClient(
            baseUrl = "https://test",
            tokenProvider = RealTokenProvider(store),
            errorBus = bus,
            engine = MockEngine { request -> with(backend) { handle(request) } }
        )
        val remote = IccRemoteDataSource(client, bus)
        val auth = AuthRepository(remote, store)

        /** Simulates a cold start with a persisted session. */
        suspend fun persisted(tokens: AuthTokens) {
            store.save(AuthSession(User(1, "kevin"), emptyList(), Capabilities(), tokens))
        }
    }

    /** Runs on a real dispatcher with a wall-clock timeout so a deadlock fails instead of hanging. */
    private fun realTest(block: suspend () -> Unit) = runTest {
        withContext(Dispatchers.Default) { withTimeout(10_000) { block() } }
    }

    @Test
    fun expiredAccessToken_isRefreshedTransparently() = realTest {
        val h = Harness()
        val tokens = h.backend.issue("kevin")
        h.backend.validAccess.clear() // access expired
        h.persisted(tokens)

        val me = h.remote.getMe()

        assertEquals("kevin", me.user.username)
        assertEquals(1, h.backend.refreshCalls)
        // The rotated refresh token must be persisted, or the next cold start reuses a dead one.
        assertTrue(h.persistence.stored!!.tokens.refreshToken in h.backend.validRefresh)
    }

    @Test
    fun rejectedRefreshToken_failsFastAndEndsTheSession() = realTest {
        val h = Harness()
        val tokens = h.backend.issue("kevin")
        h.backend.validAccess.clear()
        h.backend.validRefresh.clear() // refresh token already consumed / expired
        h.persisted(tokens)

        val error = assertFailsWith<IccApiException> { h.remote.getMe() }

        assertEquals(ApiError.Kind.Unauthorized, error.error.kind)
        assertNull(h.store.current, "a rejected refresh must end the session so the app routes to login")
        assertEquals(1, h.backend.refreshCalls)
    }

    @Test
    fun refreshNetworkFailure_keepsTheSession() = realTest {
        val h = Harness()
        val tokens = h.backend.issue("kevin")
        h.backend.validAccess.clear()
        h.persisted(tokens)
        h.backend.refreshNetworkDown = true

        assertFailsWith<IccApiException> { h.remote.getMe() }
        assertNotNull(h.store.current, "a network blip during refresh must not log the user out")

        // Network back: the same (still valid) refresh token works.
        h.backend.refreshNetworkDown = false
        assertEquals("kevin", h.remote.getMe().user.username)
    }

    @Test
    fun concurrentExpiredRequests_shareOneRefresh() = realTest {
        val h = Harness()
        val tokens = h.backend.issue("kevin")
        h.backend.validAccess.clear()
        h.persisted(tokens)

        coroutineScope { List(5) { async { h.remote.getMe() } }.awaitAll() }

        assertEquals(1, h.backend.refreshCalls)
        assertNotNull(h.store.current)
    }

    @Test
    fun logoutThenLogin_usesTheNewSessionTokens() = realTest {
        val h = Harness()
        h.auth.login("alice", "good")
        h.backend.validAccess.clear() // alice's token expires / is revoked
        h.auth.logout()

        val session = h.auth.login("bob", "good")

        assertEquals("bob", session.user.username)
        assertNull(h.backend.loginAuthHeaders.last(), "login must not carry a stale bearer")
        assertEquals("bob", h.remote.getMe().user.username)
    }

    @Test
    fun wrongPassword_doesNotTriggerARefresh() = realTest {
        val h = Harness()
        h.persisted(h.backend.issue("kevin"))
        h.auth.logout()

        assertFailsWith<IccApiException> { h.auth.login("kevin", "bad") }
        assertEquals(0, h.backend.refreshCalls)
    }

    @Test
    fun changePassword_storesTheFreshPair() = realTest {
        val h = Harness()
        h.auth.login("kevin", "good")

        h.auth.changePassword("good", "better")

        // Old pair revoked server-side: only the returned pair can work.
        val stored = h.persistence.stored!!.tokens
        assertTrue(stored.refreshToken in h.backend.validRefresh)
        assertEquals("kevin", h.remote.getMe().user.username)
        assertEquals(0, h.backend.refreshCalls, "the new access token is used directly, no refresh needed")
    }

    @Test
    fun serverLogout_sendsTheRefreshTokenWithoutBearer() = realTest {
        val h = Harness()
        val session = h.auth.login("kevin", "good")
        h.backend.validAccess.clear() // access token expired, as is common at logout time

        h.auth.revokeOnServer()

        val (authorization, body) = h.backend.logoutCalls.single()
        assertNull(authorization, "an expired Bearer would be rejected with 401 before the controller")
        assertTrue(session.tokens.refreshToken in body)
        assertTrue(session.tokens.refreshToken !in h.backend.validRefresh)
    }

    @Test
    fun loginRateLimited_surfacesTheServerMessage() = realTest {
        val h = Harness()
        h.backend.loginRateLimited = true

        val error = assertFailsWith<IccApiException> { h.auth.login("kevin", "good") }.error

        assertEquals(ApiError.Kind.RateLimited, error.kind)
        assertEquals(900, error.retryAfterSeconds)
        assertEquals("Trop de tentatives de connexion. Réessayez dans 15 minutes.", error.message)
    }

    @Test
    fun changePassword_refreshTokenOnly_stillWorks() = realTest {
        val h = Harness()
        h.auth.login("kevin", "good")
        h.backend.passwordReturnsRefreshOnly = true

        h.auth.changePassword("good", "better")

        assertEquals("kevin", h.remote.getMe().user.username)
        assertEquals(1, h.backend.refreshCalls, "one refresh with the new refresh token")
        assertNotNull(h.store.current)
    }
}
