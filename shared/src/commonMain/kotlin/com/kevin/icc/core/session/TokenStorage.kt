package com.kevin.icc.core.session

/** expect/actual secure storage. Android: Keystore-encrypted prefs. iOS: Keychain. */
expect class TokenStorage() : SessionPersistence {
    override fun load(): PersistedSession?
    override fun save(session: PersistedSession)
    override fun clear()
}
