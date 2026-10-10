package com.kevin.icc.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.platform.AppBuildConfig
import com.kevin.icc.core.util.ValidationUtils
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.AuthSession
import com.kevin.icc.domain.model.IccApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    // Compte de test prérempli dans le flavor dev uniquement (config locale non versionnée) ; vide en prod.
    val login: String = if (AppBuildConfig.isDevEnvironment) AppBuildConfig.devLogin else "",
    val password: String = if (AppBuildConfig.isDevEnvironment) AppBuildConfig.devPassword else "",
    val submitting: Boolean = false,
    val error: String? = null
) {
    val canSubmit: Boolean get() = ValidationUtils.isValidLogin(login) && password.isNotBlank() && !submitting
}

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onLoginChange(value: String) = _state.update { it.copy(login = value, error = null) }
    fun onPasswordChange(value: String) = _state.update { it.copy(password = value, error = null) }

    /** Called once the error has been surfaced (e.g. by a snackbar) so it isn't shown again. */
    fun dismissError() = _state.update { it.copy(error = null) }

    fun submit(onSuccess: (AuthSession) -> Unit) {
        val current = _state.value
        if (!current.canSubmit) return
        _state.update { it.copy(submitting = true, error = null) }
        viewModelScope.launch {
            try {
                val session = authRepository.login(current.login.trim(), current.password)
                _state.update { it.copy(submitting = false) }
                onSuccess(session)
            } catch (e: IccApiException) {
                _state.update { it.copy(submitting = false, error = e.error.userMessage()) }
            }
        }
    }
}
