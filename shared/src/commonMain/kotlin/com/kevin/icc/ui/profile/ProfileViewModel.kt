package com.kevin.icc.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kevin.icc.data.api.UpdateMeRequest
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.domain.model.IccApiException
import com.kevin.icc.data.api.userMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileEditState(
    val saving: Boolean = false,
    val error: String? = null
)

class ProfileViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _edit = MutableStateFlow(ProfileEditState())
    val edit: StateFlow<ProfileEditState> = _edit.asStateFlow()

    /** PATCH /me; the updated session propagates through RootViewModel's session observer. */
    fun save(req: UpdateMeRequest, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _edit.value = ProfileEditState(saving = true)
            runCatching { authRepository.updateProfile(req) }
                .onSuccess {
                    _edit.value = ProfileEditState()
                    onSuccess()
                }
                .onFailure { e ->
                    _edit.value = ProfileEditState(
                        error = (e as? IccApiException)?.error?.userMessage() ?: "Échec de l'enregistrement"
                    )
                }
        }
    }

    fun clearError() { _edit.value = _edit.value.copy(error = null) }
}
