package com.kevin.icc.ui.church

import com.kevin.icc.core.auth.BiometricAuthenticator
import com.kevin.icc.core.session.CredentialStore
import com.kevin.icc.core.session.SiteCredentials
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeStore(var value: SiteCredentials?) : CredentialStore {
    override fun load() = value
    override fun save(credentials: SiteCredentials) { value = credentials }
    override fun clear() { value = null }
}

private class FakeBiometric(val available: Boolean = true, var accept: Boolean = true) : BiometricAuthenticator {
    var prompts = 0
    override suspend fun isAvailable() = available
    override suspend fun authenticate(title: String, subtitle: String): Boolean { prompts++; return accept }
}

class SiteAutofillTest {
    private val login = "https://www.iccpoissy.fr/login"
    private val creds = SiteCredentials("kevin", "pa'ss\"\\word")

    @Test
    fun detectsTheLoginPage() {
        assertTrue(SiteAutofill.isLoginPage(login))
        assertTrue(SiteAutofill.isLoginPage("https://www.iccpoissy.fr/login/?x=1"))
        assertFalse(SiteAutofill.isLoginPage("https://www.iccpoissy.fr/admin/login-history"))
        assertFalse(SiteAutofill.isLoginPage("https://www.iccpoissy.fr/admin"))
    }

    @Test
    fun fillsAfterBiometricOnLoginPageOnly() = runTest {
        val bio = FakeBiometric()
        val autofill = SiteAutofill(FakeStore(creds), bio)
        assertNull(autofill.onPageLoaded("https://www.iccpoissy.fr/admin", "t", "s"))
        assertEquals(0, bio.prompts)
        assertNotNull(autofill.onPageLoaded(login, "t", "s"))
        assertEquals(1, bio.prompts)
    }

    @Test
    fun nothingWhenBiometricRefusedOrNoCredentials() = runTest {
        assertNull(SiteAutofill(FakeStore(creds), FakeBiometric(accept = false)).onPageLoaded(login, "t", "s"))
        assertNull(SiteAutofill(FakeStore(null), FakeBiometric()).onPageLoaded(login, "t", "s"))
    }

    @Test
    fun stopsAfterAFailedAttemptUntilCredentialsChange() = runTest {
        val store = FakeStore(creds)
        val autofill = SiteAutofill(store, FakeBiometric())
        assertNotNull(autofill.onPageLoaded(login, "t", "s"))
        // Back on the login page right after the attempt: wrong password.
        assertNull(autofill.onPageLoaded(login, "t", "s"))
        assertNull(autofill.onPageLoaded(login, "t", "s"))
        store.value = creds.copy(password = "new")
        assertNotNull(autofill.onPageLoaded(login, "t", "s"))
    }

    @Test
    fun successfulAttemptKeepsAutofillEnabled() = runTest {
        val autofill = SiteAutofill(FakeStore(creds), FakeBiometric())
        assertNotNull(autofill.onPageLoaded(login, "t", "s"))
        assertNull(autofill.onPageLoaded("https://www.iccpoissy.fr/admin/nouveaux", "t", "s"))
        // Session expired later: the login page comes back and autofill runs again.
        assertNotNull(autofill.onPageLoaded(login, "t", "s"))
    }

    @Test
    fun scriptEscapesCredentials() {
        val script = SiteAutofill.fillScript(creds)
        assertTrue("\"pa'ss\\\"\\\\word\"" in script, script)
        assertTrue("_remember_me" in script)
    }
}
