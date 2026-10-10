package com.kevin.icc.core.auth

/**
 * Platform-agnostic biometric authentication (Fingerprint, FaceID, or Device PIN).
 */
interface BiometricAuthenticator {
    /** Returns true if the device supports biometric or PIN authentication. */
    suspend fun isAvailable(): Boolean

    /**
     * Triggers the system biometric prompt.
     * @param title Prompt title.
     * @param subtitle Prompt subtitle / description.
     * @return true if authentication succeeded.
     */
    suspend fun authenticate(title: String, subtitle: String): Boolean
}

expect fun createBiometricAuthenticator(): BiometricAuthenticator
