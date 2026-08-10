package com.kevin.icc.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.core.util.PasswordPolicy
import com.kevin.icc.data.api.userMessage
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.IccApiException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChangePasswordState(
    val saving: Boolean = false,
    val error: String? = null,
    val done: Boolean = false
)

class ChangePasswordViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ChangePasswordState())
    val state: StateFlow<ChangePasswordState> = _state.asStateFlow()

    /** Client-side validation then POST /me/password. */
    fun submit(current: String, new: String, confirm: String) {
        val localError = when {
            current.isBlank() -> "Renseignez votre mot de passe actuel."
            !PasswordPolicy.isAcceptable(new) -> "Mot de passe trop faible : au moins 8 caractères, un chiffre et un caractère spécial."
            new != confirm -> "Les mots de passe ne sont pas identiques."
            new == current -> "Le nouveau mot de passe doit être différent de l'actuel."
            else -> null
        }
        if (localError != null) {
            _state.value = ChangePasswordState(error = localError)
            return
        }
        viewModelScope.launch {
            _state.value = ChangePasswordState(saving = true)
            runCatching { authRepository.changePassword(current, new) }
                .onSuccess { _state.value = ChangePasswordState(done = true) }
                .onFailure { e ->
                    _state.value = ChangePasswordState(
                        error = (e as? IccApiException)?.error?.userMessage() ?: "Échec du changement de mot de passe"
                    )
                }
        }
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }
}
