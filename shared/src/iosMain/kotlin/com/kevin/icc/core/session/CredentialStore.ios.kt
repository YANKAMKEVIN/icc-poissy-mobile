package com.kevin.icc.core.session

import kotlinx.serialization.json.Json

/** Keychain item next to the session one (same accessibility: this device only). */
private class IosCredentialStore : CredentialStore {
    override fun load(): SiteCredentials? {
        val raw = Keychain.read(SERVICE, ACCOUNT) ?: return null
        return runCatching { Json.decodeFromString(SiteCredentials.serializer(), raw) }
            .getOrElse { clear(); null }
    }

    override fun save(credentials: SiteCredentials) {
        Keychain.write(SERVICE, ACCOUNT, Json.encodeToString(SiteCredentials.serializer(), credentials))
    }

    override fun clear() {
        Keychain.delete(SERVICE, ACCOUNT)
    }

    private companion object {
        const val SERVICE = "fr.iccpoissy.mobile"
        const val ACCOUNT = "site_credentials"
    }
}

actual fun createCredentialStore(): CredentialStore = IosCredentialStore()
