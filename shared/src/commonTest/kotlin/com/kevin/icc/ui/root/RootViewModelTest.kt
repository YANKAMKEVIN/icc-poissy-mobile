package com.kevin.icc.ui.root

import com.kevin.icc.core.auth.BiometricAuthenticator
import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.core.settings.AppSettings
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.AuthTokens
import com.kevin.icc.domain.model.Capabilities
import com.kevin.icc.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

import com.kevin.icc.core.session.SessionPersistence
import com.kevin.icc.core.session.PersistedSession
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.repository.AttendanceRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.setMain

class RootViewModelTest {

    private class FakeBiometric : BiometricAuthenticator {
        var available = true
        var shouldSucceed = true
        override suspend fun isAvailable() = available
        override suspend fun authenticate(title: String, subtitle: String) = shouldSucceed
    }

    private class FakeSettings : AppSettings {
        // Backing field must not be a public `var biometricEnabled` — its generated
        // setBiometricEnabled(Boolean) setter clashes (JVM) with the interface override.
        private var enabled = false
        override fun isBiometricEnabled() = enabled
        override fun setBiometricEnabled(enabled: Boolean) { this.enabled = enabled }
        private var sound = true
        override fun isScanSoundEnabled() = sound
        override fun setScanSoundEnabled(enabled: Boolean) { sound = enabled }
        var storedTheme = com.kevin.icc.core.settings.ThemeMode.System
        override fun themeMode() = storedTheme
        override fun setThemeMode(mode: com.kevin.icc.core.settings.ThemeMode) { storedTheme = mode }
        private var scans: String? = null
        override fun pendingScans() = scans
        override fun setPendingScans(json: String?) { scans = json }
    }

    private class FakePersistence : SessionPersistence {
        var session: PersistedSession? = null
        override fun load() = session
        override fun save(session: PersistedSession) { this.session = session }
        override fun clear() { session = null }
    }

    private class FakeConnectivity : ConnectivityObserver {
        override val isConnected = MutableStateFlow(true)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun testBiometricLockTransition() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)

        val persistence = FakePersistence()
        val sessionStore = SessionStore(persistence)
        val errorBus = GlobalErrorBus()
        val httpClient = HttpClient(MockEngine { respond("", HttpStatusCode.OK) })
        val remote = IccRemoteDataSource(httpClient, errorBus)
        val authRepo = AuthRepository(remote, sessionStore)
        val attendanceRepo = AttendanceRepository(remote)
        val connectivity = FakeConnectivity()
        val scanQueue = ScanQueue(attendanceRepo, connectivity, backgroundScope)
        val biometric = FakeBiometric()
        val settings = FakeSettings()

        // 1. Mock a persisted session
        val dummySession = PersistedSession(
            user = User(1, "test"),
            permissions = emptyList(),
            capabilities = Capabilities(),
            tokens = AuthTokens("a", "b")
        )
        persistence.save(dummySession)
        
        // 2. Enable biometrics
        settings.setBiometricEnabled(true)
        biometric.available = true
        biometric.shouldSucceed = false // Fail first

        val vm = RootViewModel(authRepo, errorBus, connectivity, scanQueue, biometric, settings, dispatcher) {
            "Titre" to "Sous-titre"
        }
        
        // Wait for restore()
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(RootState.BiometricLocked, vm.state.value)

        // 3. Unlock
        biometric.shouldSucceed = true
        vm.unlockWithBiometric()
        dispatcher.scheduler.advanceUntilIdle()

        assertTrue(vm.state.value is RootState.LoggedIn, "actual state = ${vm.state.value}")
    }
}
