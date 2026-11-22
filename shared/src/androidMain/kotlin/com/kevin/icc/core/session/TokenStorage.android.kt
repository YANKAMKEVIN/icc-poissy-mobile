package com.kevin.icc.core.session

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.kevin.icc.core.platform.AndroidContextProvider
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.json.Json

/** AES/GCM encryption via the Android Keystore, persisted in private SharedPreferences. */
actual class TokenStorage : SessionPersistence {

    private val preferences = AndroidContextProvider
        .requireContext()
        .getSharedPreferences(PREFERENCES_NAME, 0)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    actual override fun load(): PersistedSession? {
        val encrypted = preferences.getString(KEY_SESSION, null) ?: return null
        return runCatching {
            json.decodeFromString(PersistedSession.serializer(), decrypt(encrypted))
        }.getOrElse {
            clear()
            null
        }
    }

    actual override fun save(session: PersistedSession) {
        val raw = json.encodeToString(PersistedSession.serializer(), session)
        // commit() (synchronous) — NOT apply(). Tokens are rotated on every refresh: the backend
        // invalidates the old refresh token the instant it issues a new one. With apply()'s async
        // write, a process kill right after a rotation loses the new token, so the next cold start
        // reuses the already-invalidated one → 401 → spurious logout. commit() flushes to disk before
        // we return. Runs off the main thread (SessionStore's persistence dispatcher).
        preferences.edit().putString(KEY_SESSION, encrypt(raw)).commit()
    }

    actual override fun clear() {
        preferences.edit().clear().commit()
    }

    internal fun encrypt(raw: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(raw.encodeToByteArray())
        val iv = cipher.iv
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = iv.size.toByte()
        iv.copyInto(combined, destinationOffset = 1)
        encrypted.copyInto(combined, destinationOffset = 1 + iv.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    internal fun decrypt(value: String): String {
        val combined = Base64.decode(value, Base64.NO_WRAP)
        val ivSize = combined.firstOrNull()?.toInt() ?: error("Missing IV")
        require(ivSize > 0 && combined.size > 1 + ivSize) { "Invalid encrypted session" }
        val iv = combined.copyOfRange(1, 1 + ivSize)
        val encrypted = combined.copyOfRange(1 + ivSize, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_LENGTH, iv))
        return cipher.doFinal(encrypted).decodeToString()
    }

    @Volatile private var cachedKey: SecretKey? = null

    private fun secretKey(): SecretKey = cachedKey ?: loadOrCreateKey().also { cachedKey = it }

    private fun loadOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "icc_session"
        const val KEY_SESSION = "encrypted_session"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "icc_session_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH = 128
    }
}
