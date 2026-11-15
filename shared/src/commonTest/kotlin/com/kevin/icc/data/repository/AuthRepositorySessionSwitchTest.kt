package com.kevin.icc.data.repository

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.session.PersistedSession
import com.kevin.icc.core.session.RealTokenProvider
import com.kevin.icc.core.session.SessionPersistence
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.data.api.IccApiRoutes
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.api.createIccHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Ktor bearer plugin caches the tokens it loaded. Switching users in the same process must
 * not keep sending the previous user's token.
 */
class AuthRepositorySessionSwitchTest {

    private class FakePersistence : SessionPersistence {
        var session: PersistedSession? = null
        override fun load() = session
        override fun save(session: PersistedSession) { this.session = session }
        override fun clear() { session = null }
    }

    @Test
    fun requestsAfterSwitchingUserCarryTheNewUsersToken() = runTest {
        // Authorization header seen for each request, keyed by path.
        val seen = mutableListOf<Pair<String, String?>>()
        var logins = 0
        val engine = MockEngine { request ->
            val path = request.url.encodedPath
            seen += path to request.headers[HttpHeaders.Authorization]
            val json = headersOf(HttpHeaders.ContentType, "application/json")
            when (path) {
                IccApiRoutes.LOGIN -> {
                    logins++
                    val user = if (logins == 1) "a" else "b"
                    respond("""{"token":"access-$user","refresh_token":"refresh-$user"}""", headers = json)
                }
                IccApiRoutes.ME -> respond("""{"user":{"id":1,"username":"x"}}""", headers = json)
                else -> respond("{}", headers = json)
            }
        }
        val store = SessionStore(FakePersistence())
        val client = createIccHttpClient(
            baseUrl = "https://api.test",
            tokenProvider = RealTokenProvider(store),
            errorBus = GlobalErrorBus(),
            engine = engine
        )
        val remote = IccRemoteDataSource(client, GlobalErrorBus())
        val repo = AuthRepository(remote, store)

        repo.login("alice", "pw")
        assertEquals("Bearer access-a", seen.last { it.first == IccApiRoutes.ME }.second)

        repo.logout()
        repo.login("bob", "pw")
        assertEquals("Bearer access-b", seen.last { it.first == IccApiRoutes.ME }.second)

        remote.getMe()
        assertEquals("Bearer access-b", seen.last().second)
    }
}
