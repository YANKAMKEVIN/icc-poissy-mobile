package com.kevin.icc.core.session

import com.kevin.icc.core.platform.AndroidContextProvider
import io.github.aakira.napier.Napier
import kotlinx.serialization.json.Json

/** Same Keystore AES/GCM key as the session, in a separate private preferences file. */
private class AndroidCredentialStore : CredentialStore {
    private val cipher = TokenStorage()
    private val preferences = AndroidContextProvider.requireContext().getSharedPreferences(PREFERENCES_NAME, 0)

    override fun load(): SiteCredentials? {
        val encrypted = preferences.getString(KEY, null) ?: return null
        return runCatching { Json.decodeFromString(SiteCredentials.serializer(), cipher.decrypt(encrypted)) }
            .getOrElse { clear(); null }
    }

    override fun save(credentials: SiteCredentials) {
        runCatching {
            val raw = Json.encodeToString(SiteCredentials.serializer(), credentials)
            preferences.edit().putString(KEY, cipher.encrypt(raw)).commit()
        }.onFailure { Napier.w("credential save failed", it, tag = "Credentials") }
    }

    override fun clear() {
        preferences.edit().clear().commit()
    }

    private companion object {
        const val PREFERENCES_NAME = "icc_site_credentials"
        const val KEY = "encrypted_credentials"
    }
}

actual fun createCredentialStore(): CredentialStore = AndroidCredentialStore()
