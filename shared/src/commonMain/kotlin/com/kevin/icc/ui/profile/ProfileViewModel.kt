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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kevin.icc.core.platform.toAvatarJpeg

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

    private val _avatarBusy = MutableStateFlow(false)
    val avatarBusy: StateFlow<Boolean> = _avatarBusy.asStateFlow()

    fun uploadAvatar(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        viewModelScope.launch {
            _avatarBusy.value = true
            // Always re-encode: iPhone photos are HEIC (rejected by the API, which takes
            // png/jpeg/webp) and full-size photos weigh several MB.
            val jpeg = withContext(Dispatchers.Default) { runCatching { toAvatarJpeg(bytes) }.getOrNull() }
            if (jpeg == null) {
                _edit.value = _edit.value.copy(error = "Format d'image non pris en charge")
                _avatarBusy.value = false
                return@launch
            }
            runCatching { authRepository.updateAvatar(jpeg, "avatar.jpg", "image/jpeg") }
                .onFailure { e -> _edit.value = _edit.value.copy(error = errorText(e, "Échec de l'envoi de la photo")) }
            _avatarBusy.value = false
        }
    }

    fun removeAvatar() {
        viewModelScope.launch {
            _avatarBusy.value = true
            runCatching { authRepository.removeAvatar() }
                .onFailure { e -> _edit.value = _edit.value.copy(error = errorText(e, "Échec de la suppression")) }
            _avatarBusy.value = false
        }
    }

    private fun errorText(e: Throwable, fallback: String) =
        (e as? IccApiException)?.error?.userMessage() ?: fallback
}
