package com.kevin.icc.ui.root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AuthRepository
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
    data class LoggedIn(val session: AuthSession) : RootState
}

class RootViewModel(
    private val authRepository: AuthRepository,
    private val errorBus: GlobalErrorBus,
    private val connectivity: ConnectivityObserver,
    private val scanQueue: ScanQueue,
    private val biometric: BiometricAuthenticator,
    private val settings: AppSettings
) : ViewModel() {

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
                    logout()
                } else {
                    _globalError.value = error
                }
            }
        }
    }

    fun dismissGlobalError() {
        _globalError.value = null
    }

    /** If the live session is cleared while logged in (failed refresh), route back to login. */
    private fun observeSessionExpiry() {
        viewModelScope.launch {
            authRepository.sessionFlow.collect { session ->
                if (session == null && _state.value is RootState.LoggedIn) {
                    _state.value = RootState.LoggedOut
                }
            }
        }
    }

    private fun restore() {
        viewModelScope.launch {
            try {
                // Perform the potentially heavy/blocking disk I/O and decryption off the main thread.
                val restored = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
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
            }
        }
    }

    fun unlockWithBiometric() {
        viewModelScope.launch {
            val title = getString(Res.string.biometric_title)
            val subtitle = getString(Res.string.biometric_subtitle)
            
            if (biometric.authenticate(title, subtitle)) {
                val session = authRepository.currentSession
                if (session != null) {
                    proceedToLoggedIn(session)
                } else {
                    // This shouldn't happen if restore() was successful
                    _state.value = RootState.LoggedOut
                }
            } else {
                // Stay on BiometricLocked state; user can tap a button to retry
                _state.value = RootState.BiometricLocked
            }
        }
    }

    private fun proceedToLoggedIn(session: AuthSession) {
        // IMPORTANT: do a SINGLE /me refresh *before* rendering the app.
        //
        // The access token lives 60 min; on a cold start after it expired, the first
        // authenticated call triggers a token refresh. The backend ROTATES the refresh
        // token (the old one is invalidated the instant a new one is issued). If we render
        // LoggedIn immediately, the screens start polling in parallel with this refresh;
        // several requests then hit 401 at once and each tries to refresh with the same
        // (now-stale) refresh token — the losers get 401 → the session is cleared →
        // spurious logout ("biometric OK → loading → login"). Serialising startup so only
        // /me is in flight guarantees exactly one refresh.
        _state.value = RootState.Restoring

        viewModelScope.launch {
            // Timeout so a flaky network can't wedge us in the loading state forever.
            val outcome = kotlinx.coroutines.withTimeoutOrNull(10_000) {
                runCatching { authRepository.refreshMe() }
            }
            _state.value = when {
                // Timed out — show the app with the cached session (offline-friendly).
                outcome == null -> RootState.LoggedIn(session)
                outcome.isSuccess -> RootState.LoggedIn(outcome.getOrNull() ?: session)
                else -> {
                    Napier.w("refreshMe failed on startup", outcome.exceptionOrNull(), tag = "Root")
                    // Session cleared (expired/invalid refresh token) → back to login.
                    // Any other failure (network/server) → keep the cached session, work offline.
                    if (authRepository.currentSession == null) RootState.LoggedOut
                    else RootState.LoggedIn(session)
                }
            }
        }
    }

    fun onLoggedIn(session: AuthSession) {
        _state.value = RootState.LoggedIn(session)
    }

    fun logout() {
        authRepository.logout()
        _state.value = RootState.LoggedOut
    }
}
