package com.kevin.icc.core.session

import kotlinx.serialization.Serializable

/**
 * The app login, kept encrypted (Android Keystore / iOS Keychain) only to fill the website's own
 * login form in the Église tab, after a biometric check. Cleared on logout.
 * Temporary: to be removed once the back offers an app-token → web-session bridge.
 */
@Serializable
data class SiteCredentials(val login: String, val password: String)

interface CredentialStore {
    fun load(): SiteCredentials?
    fun save(credentials: SiteCredentials)
    fun clear()
}

/** Default for tests and callers that don't need the website autofill. */
object NoCredentialStore : CredentialStore {
    override fun load(): SiteCredentials? = null
    override fun save(credentials: SiteCredentials) = Unit
    override fun clear() = Unit
}

expect fun createCredentialStore(): CredentialStore
