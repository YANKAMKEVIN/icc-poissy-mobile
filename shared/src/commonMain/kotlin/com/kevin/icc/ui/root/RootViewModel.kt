package com.kevin.icc.ui.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.data.repository.NavetteRepository
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.kevin.icc.domain.model.ApiError
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.core.auth.BiometricAuthenticator
import com.kevin.icc.core.settings.AppSettings
import io.github.aakira.napier.Napier
import iccmobile.shared.generated.resources.Res
import iccmobile.shared.generated.resources.biometric_title
import iccmobile.shared.generated.resources.biometric_subtitle
import org.jetbrains.compose.resources.getString
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface RootState {
    data object Restoring : RootState
    data object BiometricLocked : RootState
    data object LoggedOut : RootState
    data object LoggingOut : RootState
    data class LoggedIn(val session: AuthSession) : RootState
}

class RootViewModel(
    private val authRepository: AuthRepository,
    private val errorBus: GlobalErrorBus,
    private val connectivity: ConnectivityObserver,
    private val scanQueue: ScanQueue,
    private val biometric: BiometricAuthenticator,
    private val settings: AppSettings,
    // Injectable so tests are deterministic; the disk read/decrypt runs off the main thread in prod.
    private val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    // Biometric prompt copy. Default loads the localized strings; injectable so unit tests don't
    // depend on the Compose resource loader (its suspend read isn't driven by the virtual clock).
    private val biometricPrompt: suspend () -> Pair<String, String> = {
        getString(Res.string.biometric_title) to getString(Res.string.biometric_subtitle)
    },
    // Ends an active shuttle before the token goes away on logout (null in tests).
    private val navette: NavetteRepository? = null
) : ViewModel() {

    /**
     * Owner of every screen ViewModel of the signed-in session. There is no NavHost, so without it
     * all ViewModels live at Activity scope and survive logout: the next user would inherit the
     * driver's GPS loop, pending -12 ans commits, cached lists... Held here (not in composition)
     * so it survives configuration changes; cleared and replaced whenever the session ends.
     */
    var sessionViewModelStoreOwner: ViewModelStoreOwner = newSessionOwner()
        private set

    private fun newSessionOwner() = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    private fun endSessionScope() {
        val old = sessionViewModelStoreOwner
        sessionViewModelStoreOwner = newSessionOwner()
        old.viewModelStore.clear()
    }

    override fun onCleared() {
        sessionViewModelStoreOwner.viewModelStore.clear()
        super.onCleared()
    }

    private val _state = MutableStateFlow<RootState>(RootState.Restoring)
    val state: StateFlow<RootState> = _state.asStateFlow()

    private val _globalError = MutableStateFlow<ApiError?>(null)
    val globalError: StateFlow<ApiError?> = _globalError.asStateFlow()
    
    val isConnected: StateFlow<Boolean> = connectivity.isConnected
    val pendingScans: StateFlow<Int> = MutableStateFlow(0).apply {
        viewModelScope.launch {
            scanQueue.pending.collect { value = it.size }
        }
    }

    private val _isBiometricEnabled = MutableStateFlow(settings.isBiometricEnabled())
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    fun toggleBiometric(enabled: Boolean) {
        settings.setBiometricEnabled(enabled)
        _isBiometricEnabled.value = enabled
    }

    init {
        observeSessionExpiry()
        observeGlobalErrors()
        restore()
    }

    private fun observeGlobalErrors() {
        viewModelScope.launch {
            errorBus.errors.collect { error ->
                if (error.kind == ApiError.Kind.Unauthorized) {
                    // Session expired: tokens are gone, nothing to tell the server. Pending scans
                    // are kept so they replay once the usher signs back in.
                    if (_state.value is RootState.LoggedIn) endSession()
                } else {
                    _globalError.value = error
                }
            }
        }
    }

    fun dismissGlobalError() {
        _globalError.value = null
    }

    /**
     * Keep the logged-in state in sync with the live session: a cleared session (failed refresh)
     * routes back to login; an updated session (e.g. profile edit) refreshes the screen.
     */
    private fun observeSessionExpiry() {
        viewModelScope.launch {
            authRepository.sessionFlow.collect { session ->
                val current = _state.value
                if (current is RootState.LoggedIn) {
                    when {
                        session == null -> endSession()
                        session != current.session -> _state.value = RootState.LoggedIn(session)
                    }
                }
            }
        }
    }

    private fun restore() {
        // Watchdog: the launch spinner (Restoring) has no controls, so we must never sit on it
        // forever. If restore hasn't reached a decision (LoggedIn / BiometricLocked / LoggedOut)
        // within the deadline — e.g. a wedged disk read after a reinstall — fall back to login.
        val watchdog = viewModelScope.launch {
            kotlinx.coroutines.delay(12_000)
            if (_state.value is RootState.Restoring) {
                Napier.w("Restore stuck on the launch screen — routing to login", tag = "Root")
                _state.value = RootState.LoggedOut
            }
        }
        viewModelScope.launch {
            try {
                // Perform the potentially heavy/blocking disk I/O and decryption off the main thread.
                val restored = kotlinx.coroutines.withContext(ioDispatcher) {
                    authRepository.restoreSession()
                }

                if (restored == null) {
                    _state.value = RootState.LoggedOut
                    return@launch
                }

                // If biometric is enabled and available, lock the app first.
                if (settings.isBiometricEnabled() && biometric.isAvailable()) {
                    _state.value = RootState.BiometricLocked
                    // Try to unlock immediately
                    unlockWithBiometric()
                } else {
                    proceedToLoggedIn(restored)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e // never swallow cancellation
            } catch (e: Exception) {
                Napier.e("Critical failure during session restore", e, tag = "Root")
                _state.value = RootState.LoggedOut
            } finally {
                // We've left the Restoring state (or errored out) — stop the watchdog.
                watchdog.cancel()
            }
        }
    }

    fun unlockWithBiometric() {
        viewModelScope.launch {
            try {
                val (title, subtitle) = biometricPrompt()

                if (biometric.authenticate(title, subtitle)) {
                    val session = authRepository.currentSession
                    if (session != null) {
                        proceedToLoggedIn(session)
                    } else {
                        // This shouldn't happen if restore() was successful
                        _state.value = RootState.LoggedOut
                    }
                } else {
                    // Stay on BiometricLocked state; user can tap a button to retry / log out.
                    _state.value = RootState.BiometricLocked
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // A failure loading the prompt strings or presenting the prompt must not wedge the
                // app: fall back to the lock screen, which always offers Retry / Log out.
                Napier.w("Biometric unlock failed", e, tag = "Root")
                _state.value = RootState.BiometricLocked
            }
        }
    }

    private fun proceedToLoggedIn(session: AuthSession) {
        // Show the app immediately with the cached session, then refresh in the background.
        // The token-rotation logout is handled at the source: the refresh token is now persisted
        // synchronously (commit(), see TokenStorage) and Ktor already single-flights the refresh,
        // so concurrent startup requests coalesce into one refresh rather than racing the rotation.
        _state.value = RootState.LoggedIn(session)

        viewModelScope.launch {
            // Timeout so a flaky network can't wedge us forever.
            kotlinx.coroutines.withTimeoutOrNull(10_000) {
                runCatching { authRepository.refreshMe() }
                    .onSuccess { updated -> if (updated != null) _state.value = RootState.LoggedIn(updated) }
                    .onFailure { e ->
                        Napier.w("refreshMe failed on startup", e, tag = "Root")
                        // A real session-expiry (401) clears the store; the sessionFlow observer
                        // then routes to login. Any other failure keeps the cached session (offline).
                        if (authRepository.currentSession == null) _state.value = RootState.LoggedOut
                    }
            }
        }
    }

    fun onLoggedIn(session: AuthSession) {
        _state.value = RootState.LoggedIn(session)
    }

    /** User-initiated logout: close the shuttle and drop queued scans while the token still works. */
    fun logout() {
        if (_state.value is RootState.LoggedIn) _state.value = RootState.LoggingOut
        viewModelScope.launch {
            try {
                kotlinx.coroutines.withTimeoutOrNull(5_000) {
                    runCatching { navette?.stopIfDriving() }
                        .onFailure { Napier.w("navette stop on logout failed", it, tag = "Root") }
                    // Revoke the refresh token server-side (it would otherwise stay valid 30 days).
                    runCatching { authRepository.revokeOnServer() }
                        .onFailure { Napier.w("server logout failed", it, tag = "Root") }
                }
                scanQueue.clear()
            } finally {
                endSession()
            }
        }
    }

    private fun endSession() {
        _state.value = RootState.LoggedOut
        endSessionScope()
        authRepository.logout()
    }
}
