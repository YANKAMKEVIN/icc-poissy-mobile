package com.kevin.icc.core.auth

import androidx.biometric.BiometricManager
import android.os.Build
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.kevin.icc.core.platform.AndroidContextProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * App-open lock (no crypto operation), so a "weak" biometric is acceptable. Also required for
 * compatibility: BIOMETRIC_STRONG | DEVICE_CREDENTIAL is unsupported on API 28-29 (canAuthenticate
 * returns an error and the lock silently disappears), and on API < 28.
 */
private val ALLOWED_AUTHENTICATORS =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) BIOMETRIC_STRONG or DEVICE_CREDENTIAL
    else BIOMETRIC_WEAK or DEVICE_CREDENTIAL

private class AndroidBiometricAuthenticator : BiometricAuthenticator {

    override suspend fun isAvailable(): Boolean {
        val context = AndroidContextProvider.requireContext()
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(ALLOWED_AUTHENTICATORS)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    override suspend fun authenticate(title: String, subtitle: String): Boolean {
        val activity = AndroidContextProvider.getActivity() ?: return false
        val executor = ContextCompat.getMainExecutor(activity)

        return suspendCancellableCoroutine { continuation ->
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        continuation.resume(true)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        continuation.resume(false)
                    }

                    override fun onAuthenticationFailed() {
                        // Keep the prompt open; do nothing yet
                    }
                }
            )

            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
                .build()

            prompt.authenticate(info)
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }
    }
}

actual fun createBiometricAuthenticator(): BiometricAuthenticator = AndroidBiometricAuthenticator()
