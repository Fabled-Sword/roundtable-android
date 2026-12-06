package com.fabledsword.roundtable.ui.profile

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.ProfileUpdate
import com.fabledsword.roundtable.models.wire.SelfUser
import com.fabledsword.roundtable.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val statusText: String = "",
    val avatarPath: String? = null,
    val saving: Boolean = false,
    val uploadingAvatar: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
)

private fun profileStateFrom(user: SelfUser?): ProfileUiState =
    ProfileUiState(
        displayName = user?.displayName.orEmpty(),
        handle = user?.handle.orEmpty(),
        bio = user?.bio.orEmpty(),
        statusText = user?.statusText.orEmpty(),
        avatarPath = user?.avatarPath,
    )

/** Edits the signed-in user's profile (name/bio/status + digest/push toggles) and
 *  avatar. Seeds from the persisted current user; on save the fresh self view is
 *  written back through the repository. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    authStore: AuthStore,
    auth: AuthController,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    var state by mutableStateOf(profileStateFrom(auth.currentUser()))
        private set

    val canSave: Boolean
        get() = state.displayName.isNotBlank() && !state.saving && !state.uploadingAvatar

    fun onDisplayNameChange(value: String) {
        state = state.copy(displayName = value, message = null)
    }

    fun onBioChange(value: String) {
        state = state.copy(bio = value, message = null)
    }

    fun onStatusChange(value: String) {
        state = state.copy(statusText = value, message = null)
    }

    fun save() {
        if (!canSave) return
        viewModelScope.launch {
            state = state.copy(saving = true, message = null)
            val update = ProfileUpdate(
                displayName = state.displayName.trim(),
                bio = state.bio.trim(),
                statusText = state.statusText.trim(),
            )
            runCatching { repository.updateProfile(update) }
                .onSuccess { user -> state = profileStateFrom(user).copy(message = SAVED) }
                .onFailure { state = state.copy(saving = false, message = SAVE_ERROR, isError = true) }
        }
    }

    fun uploadAvatar(uri: Uri) {
        if (state.uploadingAvatar) return
        viewModelScope.launch {
            state = state.copy(uploadingAvatar = true, message = null)
            runCatching { repository.uploadAvatar(uri) }
                .onSuccess { user -> state = state.copy(avatarPath = user.avatarPath, uploadingAvatar = false) }
                .onFailure { state = state.copy(uploadingAvatar = false, message = AVATAR_ERROR, isError = true) }
        }
    }

    private companion object {
        const val SAVED = "Profile saved."
        const val SAVE_ERROR = "Couldn't save. Try again."
        const val AVATAR_ERROR = "Couldn't upload the photo. Try again."
    }
}
