package com.kevin.icc.core.auth

import kotlinx.cinterop.ExperimentalForeignApi
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics
import platform.Foundation.NSError
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
private class IosBiometricAuthenticator : BiometricAuthenticator {

    override suspend fun isAvailable(): Boolean {
        val context = LAContext()
        return context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, null)
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun authenticate(title: String, subtitle: String): Boolean {
        val context = LAContext()
        context.localizedFallbackTitle = "" // Hide "Enter Password" button if we want to handle fallback ourselves or use system's
        
        return suspendCancellableCoroutine { continuation ->
            // LAPolicyDeviceOwnerAuthentication includes Biometrics OR Passcode fallback automatically
            context.evaluatePolicy(
                policy = LAPolicyDeviceOwnerAuthentication,
                localizedReason = "$title: $subtitle"
            ) { success, error ->
                continuation.resume(success)
            }
        }
    }
}

actual fun createBiometricAuthenticator(): BiometricAuthenticator = IosBiometricAuthenticator()
