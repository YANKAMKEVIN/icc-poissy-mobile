package com.kevin.icc.data.repository

import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.domain.model.AuthSession

class AuthRepository(
    private val remote: IccRemoteDataSource,
    private val sessionStore: SessionStore
) {
    /** Restore a persisted session at startup (no network). */
    fun restoreSession(): AuthSession? = sessionStore.restore()

    val currentSession: AuthSession? get() = sessionStore.current

    /** Live session; becomes null when a failed token refresh clears it (session expiry). */
    val sessionFlow get() = sessionStore.session

    /** Login, then fetch /me to get user + capabilities, and persist the full session. */
    suspend fun login(login: String, password: String): AuthSession {
        // Never send a previous user's cached token along with the login request.
        remote.clearAuthTokenCache()
        val tokens = remote.login(login, password)
        // Seed the store so the /me call is authenticated.
        sessionStore.save(
            AuthSession(
                user = com.kevin.icc.domain.model.User(id = -1, username = login),
                permissions = emptyList(),
                capabilities = com.kevin.icc.domain.model.Capabilities(),
                tokens = tokens
            )
        )
        // Make the Auth plugin reload the new tokens from the store instead of its cache.
        remote.clearAuthTokenCache()
        val me = remote.getMe()
        val session = AuthSession(
            user = me.user,
            permissions = me.permissions,
            capabilities = me.capabilities,
            tokens = tokens
        )
        sessionStore.save(session)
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
     * Change the password (POST /me/password). The server revokes every session, this one included,
     * so the new token pair it returns replaces the stored one; otherwise the next request would 401.
     */
    suspend fun changePassword(current: String, new: String) {
        val tokens = remote.changePassword(current, new)
        sessionStore.updateTokens(tokens)
        remote.clearAuthTokenCache()
    }

    /**
     * Sign out on this device. The local session is cleared first, so no stale token is sent; the
     * server is then told to revoke the refresh token (best effort: the local logout stands either way).
     */
    suspend fun logout() {
        val refresh = sessionStore.refreshToken
        sessionStore.clear()
        remote.clearAuthTokenCache()
        if (refresh != null) runCatching { remote.logout(refresh) }
    }
}
