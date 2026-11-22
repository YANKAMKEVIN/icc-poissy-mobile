package com.kevin.icc.ui.church

import com.kevin.icc.core.auth.BiometricAuthenticator
import com.kevin.icc.core.session.CredentialStore
import com.kevin.icc.core.session.SiteCredentials
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/**
 * Signs the user in on the website's own login page with the app login (same account), after a
 * fingerprint / Face ID / device PIN check, so the Église tab doesn't ask for a second login.
 *
 * One attempt at a time: if the site shows its login page again right after an attempt (wrong or
 * outdated password), autofill stops for these credentials and the user types it themselves; a new
 * app login or password change (new credentials) re-enables it.
 */
class SiteAutofill(
    private val credentials: CredentialStore,
    private val biometric: BiometricAuthenticator
) {
    private var pendingAttempt: SiteCredentials? = null
    private var failedFor: SiteCredentials? = null

    /** Called when a page has finished loading. Returns the script to run, or null. */
    suspend fun onPageLoaded(url: String?, title: String, subtitle: String): String? {
        val onLogin = url != null && isLoginPage(url)
        pendingAttempt?.let { attempted ->
            pendingAttempt = null
            if (onLogin) { failedFor = attempted; return null }
        }
        if (!onLogin) return null
        val saved = credentials.load() ?: return null
        if (saved == failedFor) return null
        // No screen lock on the device: the app session itself is already unprotected.
        if (biometric.isAvailable() && !biometric.authenticate(title, subtitle)) return null
        pendingAttempt = saved
        return fillScript(saved)
    }

    companion object {
        fun isLoginPage(url: String): Boolean {
            val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?').substringBefore('#')
            return path.trimEnd('/') == "login"
        }

        /** Fills the Symfony form (`_username`, `_password`, `_remember_me`) and submits it. */
        fun fillScript(credentials: SiteCredentials): String {
            // JSON string literals are valid JS string literals: safe against quotes / backslashes.
            val login = Json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(credentials.login))
            val password = Json.encodeToString(JsonPrimitive.serializer(), JsonPrimitive(credentials.password))
            return """
                (function() {
                  var u = document.querySelector('input[name="_username"]');
                  var p = document.querySelector('input[name="_password"]');
                  if (!u || !p || !p.form) return 'no-form';
                  u.value = $login;
                  p.value = $password;
                  var r = document.querySelector('input[name="_remember_me"]');
                  if (r) r.checked = true;
                  if (p.form.requestSubmit) p.form.requestSubmit(); else p.form.submit();
                  return 'ok';
                })();
            """.trimIndent()
        }
    }
}
