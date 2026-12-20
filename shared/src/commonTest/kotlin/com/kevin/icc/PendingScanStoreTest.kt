package com.kevin.icc

import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.settings.AppSettings
import com.kevin.icc.core.settings.ThemeMode
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.offline.PendingScan
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.offline.SettingsPendingScanStore
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.domain.model.ScanResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Scans made offline survive the app being killed before the network comes back. */
class PendingScanStoreTest {

    private class MemorySettings : AppSettings {
        var scans: String? = null
        override fun isBiometricEnabled() = false
        override fun setBiometricEnabled(enabled: Boolean) = Unit
        override fun isScanSoundEnabled() = true
        override fun setScanSoundEnabled(enabled: Boolean) = Unit
        override fun themeMode() = ThemeMode.System
        override fun setThemeMode(mode: ThemeMode) = Unit
        override fun pendingScans() = scans
        override fun setPendingScans(json: String?) { scans = json }
    }

    private class Repo : AttendanceRepository(IccRemoteDataSource(
        HttpClient(MockEngine { respond("", HttpStatusCode.OK) }), GlobalErrorBus()
    )) {
        var offline = true
        val sent = mutableListOf<String>()
        override suspend fun scan(token: String, serviceId: Int, scannedAt: String): ScanResult {
            if (offline) throw IccApiException(ApiError(null, "No net", ApiError.Kind.Network))
            sent += token
            return ScanResult(status = "ok")
        }
    }

    private class Connectivity(online: Boolean) : ConnectivityObserver {
        override val isConnected = MutableStateFlow(online)
    }

    @Test
    fun storeRoundTripsAndForgetsAnEmptyQueue() {
        val settings = MemorySettings()
        val store = SettingsPendingScanStore(settings)
        val scans = listOf(PendingScan("a", 1), PendingScan("b", 2))
        store.save(scans)
        assertEquals(scans, SettingsPendingScanStore(settings).load())
        store.save(emptyList())
        assertNull(settings.scans)
        assertEquals(emptyList(), store.load())
    }

    @Test
    fun unreadableContentIsAnEmptyQueue() {
        val settings = MemorySettings().apply { scans = "{not json" }
        assertEquals(emptyList(), SettingsPendingScanStore(settings).load())
    }

    @Test
    fun aQueuedScanIsReplayedByTheNextRunOfTheApp() = runTest {
        val settings = MemorySettings()
        val firstRepo = Repo()
        val first = ScanQueue(firstRepo, Connectivity(false), backgroundScope, store = SettingsPendingScanStore(settings))
        first.submit("door", 3)
        assertEquals(1, first.pending.value.size)

        // App killed; a new process starts with the network back.
        val secondRepo = Repo().apply { offline = false }
        val second = ScanQueue(secondRepo, Connectivity(true), backgroundScope, store = SettingsPendingScanStore(settings))
        assertEquals(listOf("door" to 3), second.pending.value.map { it.token to it.serviceId })
        testScheduler.runCurrent()

        assertEquals(listOf("door"), secondRepo.sent)
        assertEquals(0, second.pending.value.size)
        assertNull(settings.scans)
    }
}
