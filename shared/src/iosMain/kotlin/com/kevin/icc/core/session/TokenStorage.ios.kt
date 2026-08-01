package com.kevin.icc.core.session

import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.serialization.json.Json
import platform.CoreFoundation.CFDataGetBytePtr
import platform.CoreFoundation.CFDataGetLength
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryCreate
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringCreateWithCString
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFStringEncodingUTF8
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.CoreFoundation.CFDataCreate
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/** Keychain-backed secure session storage (kSecClassGenericPassword). */
@OptIn(ExperimentalForeignApi::class)
actual class TokenStorage : SessionPersistence {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    actual override fun load(): PersistedSession? {
        val raw = Keychain.read(SERVICE, ACCOUNT) ?: return null
        return runCatching { json.decodeFromString(PersistedSession.serializer(), raw) }
            .getOrElse { clear(); null }
    }

    actual override fun save(session: PersistedSession) {
        val raw = json.encodeToString(PersistedSession.serializer(), session)
        Keychain.write(SERVICE, ACCOUNT, raw)
    }

    actual override fun clear() {
        Keychain.delete(SERVICE, ACCOUNT)
    }

    private companion object {
        const val SERVICE = "fr.iccpoissy.mobile"
        const val ACCOUNT = "session"
    }
}

@OptIn(ExperimentalForeignApi::class)
private object Keychain {

    fun write(service: String, account: String, value: String) {
        delete(service, account)
        val serviceCF = service.toCFString()
        val accountCF = account.toCFString()
        val dataCF = value.toCFData()
        val query = dictionaryOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceCF,
            kSecAttrAccount to accountCF,
            kSecValueData to dataCF
        )
        SecItemAdd(query, null)
        CFRelease(query)
        serviceCF?.let { CFRelease(it) }
        accountCF?.let { CFRelease(it) }
        dataCF?.let { CFRelease(it) }
    }

    fun read(service: String, account: String): String? = memScoped {
        val serviceCF = service.toCFString()
        val accountCF = account.toCFString()
        val query = dictionaryOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceCF,
            kSecAttrAccount to accountCF,
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne
        )
        val result = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(query, result.ptr)
        CFRelease(query)
        serviceCF?.let { CFRelease(it) }
        accountCF?.let { CFRelease(it) }
        if (status != errSecSuccess) return@memScoped null

        val data: CFDataRef = result.value?.reinterpret() ?: return@memScoped null
        val length = CFDataGetLength(data)
        val bytes = CFDataGetBytePtr(data) ?: return@memScoped null
        val kotlinBytes = ByteArray(length.toInt()) { bytes[it].toByte() }
        CFRelease(result.value)
        kotlinBytes.decodeToString()
    }

    fun delete(service: String, account: String) {
        val serviceCF = service.toCFString()
        val accountCF = account.toCFString()
        val query = dictionaryOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceCF,
            kSecAttrAccount to accountCF
        )
        SecItemDelete(query)
        CFRelease(query)
        serviceCF?.let { CFRelease(it) }
        accountCF?.let { CFRelease(it) }
    }

    private fun String.toCFString(): CFStringRef? =
        CFStringCreateWithCString(kCFAllocatorDefault, this, kCFStringEncodingUTF8)

    private fun String.toCFData(): CFDataRef? {
        val bytes = encodeToByteArray()
        return bytes.usePinned { pinned ->
            CFDataCreate(
                kCFAllocatorDefault,
                if (bytes.isEmpty()) null else pinned.addressOf(0).reinterpret(),
                bytes.size.convert()
            )
        }
    }

    private fun dictionaryOf(vararg pairs: Pair<CFStringRef?, CFTypeRef?>): CFDictionaryRef = memScoped {
        val n = pairs.size
        val keys = allocArray<COpaquePointerVar>(n)
        val values = allocArray<COpaquePointerVar>(n)
        pairs.forEachIndexed { i, pair ->
            keys[i] = pair.first as COpaquePointer?
            values[i] = pair.second as COpaquePointer?
        }
        CFDictionaryCreate(
            kCFAllocatorDefault,
            keys,
            values,
            n.convert(),
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )!!
    }
}
