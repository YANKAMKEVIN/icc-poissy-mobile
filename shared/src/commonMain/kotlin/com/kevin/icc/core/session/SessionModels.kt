package com.kevin.icc.core.session

import com.kevin.icc.domain.model.AuthTokens
import com.kevin.icc.domain.model.Capabilities
import com.kevin.icc.domain.model.User
import kotlinx.serialization.Serializable

/** What we persist securely between launches. */
@Serializable
data class PersistedSession(
    val user: User,
    val permissions: List<String>,
    val capabilities: Capabilities,
    val tokens: AuthTokens
)

/** Platform-backed secure storage (Keychain on iOS, Keystore-encrypted prefs on Android). */
interface SessionPersistence {
    fun load(): PersistedSession?
    fun save(session: PersistedSession)
    fun clear()
}
