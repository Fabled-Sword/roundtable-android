package com.fabledsword.roundtable.ui.groups

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.groups.GroupReviewRepository
import com.fabledsword.roundtable.groups.GroupsRepository
import com.fabledsword.roundtable.models.wire.SimilarGroup
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.nav.CreateGroup
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

data class CreateGroupUiState(
    val name: String = "",
    val description: String = "",
    val visibility: String = "public",
    val joinPolicy: String = Group.JOIN_OPEN,
    // The space's picture, once it has one. Only reachable while EDITING: a
    // space that does not exist yet has nothing to attach a file to.
    val avatarPath: String? = null,
    val uploading: Boolean = false,
    val loading: Boolean = false,
    val submitting: Boolean = false,
    val error: String? = null,
    // True once the server accepted a space that now needs approving. The
    // caller shows this rather than opening a space nobody else can see yet.
    val submittedForReview: Boolean = false,
    // Spaces that may already cover this one, refreshed as they type. The
    // cheap half of duplicate prevention: a group nobody proposes costs
    // nobody a review, and someone who sees it exists usually joins instead.
    val similar: List<SimilarGroup> = emptyList(),
)

/** Creates (POST /api/groups) or, with an editGroupId, edits (PATCH) a group.
 *  On success it hands back the group id so the caller can open it. */
@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    private val repository: GroupsRepository,
    private val review: GroupReviewRepository,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** For resolving the space's stored picture path into something loadable. */
    val baseUrl: String? = authStore.baseUrl.value

    private val editGroupId: String? = savedStateHandle.toRoute<CreateGroup>().editGroupId
    val isEdit: Boolean = editGroupId != null

    var state by mutableStateOf(CreateGroupUiState(loading = editGroupId != null))
        private set

    private var similarJob: Job? = null

    // Description is required by the server on create — it's what a reviewer
    // compares against the spaces that already exist, and what a member reads
    // to decide whether to join. Editing keeps it optional so groups made
    // before the rule aren't forced to backfill one.
    val canSubmit: Boolean
        get() = state.name.isNotBlank() &&
            (isEdit || state.description.isNotBlank()) &&
            !state.submitting && !state.loading

    init {
        if (editGroupId != null) loadForEdit(editGroupId)
    }

    private fun loadForEdit(id: String) {
        viewModelScope.launch {
            runCatching { repository.get(id) }
                .onSuccess { group ->
                    state = state.copy(
                        name = group.name,
                        description = group.description.orEmpty(),
                        visibility = group.visibility,
                        joinPolicy = group.joinPolicy,
                        avatarPath = group.avatarPath,
                        loading = false,
                    )
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun onNameChange(value: String) {
        state = state.copy(name = value.take(NAME_MAX), error = null)
        scheduleSimilarCheck()
    }

    fun onDescriptionChange(value: String) {
        state = state.copy(description = value.take(DESCRIPTION_MAX), error = null)
        scheduleSimilarCheck()
    }

    /**
     * Look for lookalikes, debounced.
     *
     * Fires on every keystroke of both fields, so without the delay this would
     * be a request per character. Cancelling the previous job is what makes the
     * result match the CURRENT text rather than whichever response landed last.
     *
     * Not offered while editing: an existing group resembling itself is noise.
     */
    private fun scheduleSimilarCheck() {
        if (isEdit) return
        similarJob?.cancel()
        val name = state.name.trim()
        val description = state.description.trim()
        if (name.length < SIMILAR_MIN_NAME) {
            state = state.copy(similar = emptyList())
            return
        }
        similarJob = viewModelScope.launch {
            delay(SIMILAR_DEBOUNCE_MS)
            // Failing soft: this is an aid while typing, and an error banner
            // over a hint would cost more than the hint is worth.
            runCatching { review.similar(name, description) }
                .onSuccess { state = state.copy(similar = it) }
        }
    }

    /**
     * Attach a picture to the space being edited.
     *
     * Uploaded on its own, immediately, rather than held until Save: the file
     * goes to a different endpoint from the rest of the form, so pretending
     * they commit together would mean a Save that half-succeeds with no way to
     * say which half.
     */
    fun onPickAvatar(uri: Uri) {
        val id = editGroupId ?: return
        state = state.copy(uploading = true, error = null)
        viewModelScope.launch {
            runCatching { repository.uploadAvatar(id, uri) }
                .onSuccess { state = state.copy(avatarPath = it.avatarPath, uploading = false) }
                .onFailure { state = state.copy(uploading = false, error = PICTURE_ERROR) }
        }
    }

    fun onVisibilityChange(value: String) {
        state = state.copy(visibility = value)
    }

    fun onJoinPolicyChange(value: String) {
        state = state.copy(joinPolicy = value)
    }

    fun submit(onDone: (String) -> Unit) {
        if (!canSubmit) return
        val id = editGroupId
        viewModelScope.launch {
            state = state.copy(submitting = true, error = null)
            val name = state.name.trim()
            val description = state.description.trim()
            runCatching {
                if (id != null) {
                    repository.update(
                        id,
                        name,
                        description.ifBlank { null },
                        state.visibility,
                        state.joinPolicy,
                    )
                } else {
                    repository.create(name, description, state.visibility, state.joinPolicy)
                }
            }
                .onSuccess { group ->
                    // A pending space has nothing to show — opening it would be
                    // a near-empty page nobody else can see. Say so instead.
                    if (group.isPending) {
                        state = state.copy(submitting = false, submittedForReview = true)
                    } else {
                        onDone(group.id)
                    }
                }
                .onFailure { failure ->
                    state = state.copy(submitting = false, error = describe(failure, id != null))
                }
        }
    }

    private fun describe(failure: Throwable, editing: Boolean): String = when {
        failure.isHttp(HTTP_FORBIDDEN) -> DISABLED_ERROR
        failure.isHttp(HTTP_BAD_REQUEST) -> DESCRIPTION_ERROR
        editing -> SAVE_ERROR
        else -> CREATE_ERROR
    }

    private fun Throwable.isHttp(code: Int): Boolean =
        this is HttpException && this.code() == code

    private companion object {
        const val NAME_MAX = 80
        const val DESCRIPTION_MAX = 500
        const val HTTP_BAD_REQUEST = 400
        const val HTTP_FORBIDDEN = 403
        const val CREATE_ERROR = "Couldn't create the group. Try again."
        const val SAVE_ERROR = "Couldn't save your changes. Try again."
        const val PICTURE_ERROR = "Couldn't upload that picture. Try a smaller image."
        // Long enough that a typed word is one request, short enough that the
        // hint arrives while they're still deciding what to call it.
        const val SIMILAR_DEBOUNCE_MS = 350L
        // Matches the server, which declines to guess from a single letter.
        const val SIMILAR_MIN_NAME = 2
        const val LOAD_ERROR = "Couldn't load the group to edit."
        const val DISABLED_ERROR = "This community doesn't allow member-created groups."
        const val DESCRIPTION_ERROR =
            "Add a description — it's what people read to decide whether to join."
    }
}
