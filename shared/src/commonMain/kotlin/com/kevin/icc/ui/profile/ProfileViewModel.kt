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

    private val _avatarBusy = MutableStateFlow(false)
    val avatarBusy: StateFlow<Boolean> = _avatarBusy.asStateFlow()

    fun uploadAvatar(bytes: ByteArray) {
        if (bytes.isEmpty()) return
        viewModelScope.launch {
            _avatarBusy.value = true
            val (mime, name) = mimeAndName(bytes)
            runCatching { authRepository.updateAvatar(bytes, name, mime) }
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

    private fun mimeAndName(b: ByteArray): Pair<String, String> = when {
        b.size >= 3 && b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() -> "image/png" to "avatar.png"
        b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() -> "image/jpeg" to "avatar.jpg"
        b.size >= 12 && b[8] == 0x57.toByte() && b[9] == 0x45.toByte() -> "image/webp" to "avatar.webp"
        else -> "image/jpeg" to "avatar.jpg"
    }
}
