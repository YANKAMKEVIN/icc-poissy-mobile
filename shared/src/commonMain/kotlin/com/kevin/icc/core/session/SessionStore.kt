package com.kevin.icc.core.session

import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.AuthTokens
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory source of truth for the current session, mirrored to secure storage.
 * The Ktor Auth plugin reads/writes tokens through here.
 */
class SessionStore(
    private val persistence: SessionPersistence,
    // Keystore/Keychain crypto + synchronous disk flush must not run on the UI thread (the token
    // refresh happens inside whatever request hit the 401 — often a scan on Main). A single
    // lane keeps writes ordered: a clear can never be overtaken by an older save.
    private val persistDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)
) {
    private val persistScope = CoroutineScope(SupervisorJob() + persistDispatcher)

    private val _session = MutableStateFlow<AuthSession?>(null)
    val session: StateFlow<AuthSession?> = _session.asStateFlow()

    val current: AuthSession? get() = _session.value
    val accessToken: String? get() = _session.value?.tokens?.token
    val refreshToken: String? get() = _session.value?.tokens?.refreshToken

    /** Load any persisted session into memory (called at startup). */
    fun restore(): AuthSession? {
        val persisted = persistence.load() ?: return null
        val session = AuthSession(
            user = persisted.user,
            permissions = persisted.permissions,
            capabilities = persisted.capabilities,
            tokens = persisted.tokens
        )
        _session.value = session
        return session
    }

    /** Updates memory now; returns once the session is durably persisted (off the main thread). */
    suspend fun save(session: AuthSession) {
        _session.value = session
        withContext(persistDispatcher) { persistence.save(
            PersistedSession(
                user = session.user,
                permissions = session.permissions,
                capabilities = session.capabilities,
                tokens = session.tokens
            )
        ) }
    }

    /** Update just the tokens (used by the refresh flow, keeps user/caps intact). */
    suspend fun updateTokens(tokens: AuthTokens) {
        val existing = _session.value ?: return
        save(existing.copy(tokens = tokens))
    }

    fun clear() {
        _session.value = null
        persistScope.launch { persistence.clear() }
    }
}
