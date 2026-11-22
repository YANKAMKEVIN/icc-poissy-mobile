package com.kevin.icc.data.repository

import com.kevin.icc.core.session.CredentialStore
import com.kevin.icc.core.session.NoCredentialStore
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.core.session.SiteCredentials
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.domain.model.AuthSession

class AuthRepository(
    private val remote: IccRemoteDataSource,
    private val sessionStore: SessionStore,
    /** Encrypted copy of the login, used only to fill the website's login form (Église tab). */
    private val siteCredentials: CredentialStore = NoCredentialStore
) {
    /** Restore a persisted session at startup (no network). */
    fun restoreSession(): AuthSession? = sessionStore.restore()

    val currentSession: AuthSession? get() = sessionStore.current

    /** Live session; becomes null when a failed token refresh clears it (session expiry). */
    val sessionFlow get() = sessionStore.session

    /** Login, then fetch /me to get user + capabilities, and persist the full session. */
    suspend fun login(login: String, password: String): AuthSession {
        val tokens = remote.login(login, password)
        // Ktor caches the bearer pair: drop the previous session's so /me uses the new one.
        remote.clearAuthCache()
        // Seed the store so the /me call is authenticated.
        sessionStore.save(
            AuthSession(
                user = com.kevin.icc.domain.model.User(id = -1, username = login),
                permissions = emptyList(),
                capabilities = com.kevin.icc.domain.model.Capabilities(),
                tokens = tokens
            )
        )
        val me = remote.getMe()
        val session = AuthSession(
            user = me.user,
            permissions = me.permissions,
            capabilities = me.capabilities,
            tokens = tokens
        )
        sessionStore.save(session)
        siteCredentials.save(SiteCredentials(login, password))
        return session
    }

    /** Re-fetch /me for an already-restored session (refreshes capabilities). */
    suspend fun refreshMe(): AuthSession? {
        val current = sessionStore.current ?: return null
        val me = remote.getMe()
        val updated = current.copy(
            user = me.user,
            permissions = me.permissions,
            capabilities = me.capabilities
        )
        sessionStore.save(updated)
        return updated
    }

    /** Edit the signed-in user's profile (PATCH /me) and persist the updated user in the session. */
    suspend fun updateProfile(req: com.kevin.icc.data.api.UpdateMeRequest): AuthSession? {
        val current = sessionStore.current ?: return null
        val updatedUser = remote.updateMe(req)
        val updated = current.copy(user = updatedUser)
        sessionStore.save(updated)
        return updated
    }

    /** Upload a new avatar (POST /me/avatar) and persist the updated user. */
    suspend fun updateAvatar(bytes: ByteArray, filename: String, mime: String): AuthSession? {
        val current = sessionStore.current ?: return null
        val updatedUser = remote.uploadAvatar(bytes, filename, mime)
        val updated = current.copy(user = updatedUser)
        sessionStore.save(updated)
        return updated
    }

    /** Remove the avatar (DELETE /me/avatar) and clear it locally. */
    suspend fun removeAvatar(): AuthSession? {
        val current = sessionStore.current ?: return null
        remote.deleteAvatar()
        val updated = current.copy(user = current.user.copy(avatar = null))
        sessionStore.save(updated)
        return updated
    }

    /**
     * Change the password (POST /me/password). The server revokes all sessions and returns a new
     * pair: store it and drop Ktor's cached bearer so the next request uses it.
     */
    suspend fun changePassword(current: String, new: String) {
        val response = remote.changePassword(current, new)
        siteCredentials.load()?.let { siteCredentials.save(it.copy(password = new)) }
        val refresh = response.refreshToken ?: return
        // If the back only returns the refresh token (block_jwts_on_revocation, under
        // discussion), keep the now-revoked access token: the next request gets a 401 and the
        // Auth plugin refreshes with the new refresh token. One extra round trip, same result.
        val token = response.token ?: sessionStore.accessToken ?: return
        sessionStore.updateTokens(com.kevin.icc.domain.model.AuthTokens(token, refresh))
        remote.clearAuthCache()
    }

    /** Best-effort server-side revocation of the current refresh token (before [logout]). */
    suspend fun revokeOnServer() {
        val refresh = sessionStore.refreshToken ?: return
        remote.logout(refresh)
    }

    fun logout() {
        sessionStore.clear()
        remote.clearAuthCache()
        siteCredentials.clear()
        // The Église tab's web session must not outlive the app session (shared devices).
        runCatching { com.kevin.icc.core.platform.clearWebSession() }
    }
}
