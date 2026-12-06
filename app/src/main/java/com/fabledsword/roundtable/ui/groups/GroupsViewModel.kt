package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.groups.GroupOffersRepository
import com.fabledsword.roundtable.groups.GroupsRepository
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupInvitation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupsUiState(
    val groups: List<Group> = emptyList(),
    // Unanswered offers. Being invited is not being added — nothing of the
    // space reaches this person until they accept, and this is the only place
    // in the app where they can.
    val invitations: List<GroupInvitation> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val answeringId: String? = null,
    // Whether this instance lets members propose spaces at all. Hidden rather
    // than 403'd: the server publishes the policy precisely so the client can
    // withhold the affordance instead of offering a button that fails.
    val canPropose: Boolean = false,
    // Whether this viewer can answer proposals — the approve_groups capability.
    val canReview: Boolean = false,
)

/** Browsable list of groups (public + the ones you're in). */
@HiltViewModel
class GroupsViewModel @Inject constructor(
    private val repository: GroupsRepository,
    private val offers: GroupOffersRepository,
    private val config: ConfigRepository,
    auth: AuthController,
) : ViewModel() {

    // Read once at construction: `auth` is a plain constructor parameter, so it
    // is in scope for initialisers and not for methods.
    private val self = auth.currentUser()

    var state by mutableStateOf(GroupsUiState())
        private set

    init {
        load()
        resolvePermissions()
    }

    /** What this instance allows and this viewer may do — one shapes the create
     *  affordance, the other the review entry point. */
    private fun resolvePermissions() {
        val reviewer = self != null && (self.isAdmin || self.capabilities.contains(APPROVE_GROUPS))
        state = state.copy(canReview = reviewer)
        viewModelScope.launch {
            runCatching { config.fetch() }.onSuccess {
                // Reviewers and admins aren't proposing, they're deciding, so
                // the member policy doesn't bind them — mirrors the server.
                state = state.copy(canPropose = it.groupCreation != CREATION_OFF || reviewer)
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.list() }
                .onSuccess { groups -> state = state.copy(groups = groups, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
        loadInvitations()
    }

    // Fetched alongside the list rather than folded into it: a failure here
    // shouldn't blank the directory, and an invitation is not a group you have.
    private fun loadInvitations() {
        viewModelScope.launch {
            runCatching { offers.invitations() }
                .onSuccess { state = state.copy(invitations = it) }
        }
    }

    fun answerInvitation(invitation: GroupInvitation, accept: Boolean, onAccepted: (String) -> Unit) {
        if (state.answeringId != null) return
        viewModelScope.launch {
            state = state.copy(answeringId = invitation.id)
            runCatching { offers.answerInvitation(invitation.id, accept) }
                .onSuccess {
                    state = state.copy(
                        invitations = state.invitations.filterNot { it.id == invitation.id },
                        answeringId = null,
                    )
                    if (accept) onAccepted(invitation.group.id) else load()
                }
                .onFailure { state = state.copy(answeringId = null, error = ANSWER_ERROR) }
        }
    }

    private companion object {
        const val APPROVE_GROUPS = "approve_groups"
        const val CREATION_OFF = "off"
        const val LOAD_ERROR = "Couldn't load groups. Try again."
        const val ANSWER_ERROR = "That didn't work. Try again."
    }
}
