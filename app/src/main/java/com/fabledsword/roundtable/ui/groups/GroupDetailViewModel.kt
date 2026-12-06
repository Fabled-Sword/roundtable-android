package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.groups.GroupOffersRepository
import com.fabledsword.roundtable.groups.GroupsRepository
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupJoinRequest
import com.fabledsword.roundtable.nav.GroupDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupDetailUiState(
    val group: Group? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: String? = null,
    // A join request is pending. There's no membership yet, so without this
    // latch the button would sit there inviting a second identical ask.
    val requested: Boolean = false,
    // Owner-side queue, only populated when joinPolicy is `request`.
    val joinRequests: List<GroupJoinRequest> = emptyList(),
)

/** A group's detail: header, membership actions (join/leave/mute), and member list. */
@HiltViewModel
class GroupDetailViewModel @Inject constructor(
    private val repository: GroupsRepository,
    private val offers: GroupOffersRepository,
    auth: AuthController,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    /** Whether the viewer administers the instance. Decides one thing here:
     *  who may hand a space on. An admin can, without being its owner or even a
     *  member — otherwise a space whose owner is suspended is frozen for good.
     *  A property rather than a function, so it costs nothing against detekt's
     *  eleven-function ceiling, which this class is already at. */
    val isAdmin: Boolean = auth.currentUser()?.isAdmin == true
    private val groupId: String = savedStateHandle.toRoute<GroupDetail>().groupId

    var state by mutableStateOf(GroupDetailUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.get(groupId) }
                .onSuccess { group ->
                    state = state.copy(group = group, loading = false)
                    loadJoinRequests(group)
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun join() = membershipAction { repository.join(groupId) }

    /** Ask to be let in. Deliberately NOT a membershipAction — nothing changes
     *  about membership until the owner answers, so reloading would show the
     *  same page and read as a no-op. */
    fun requestJoin() {
        if (state.busy || state.requested) return
        viewModelScope.launch {
            state = state.copy(busy = true, error = null)
            runCatching { offers.requestJoin(groupId) }
                .onSuccess { state = state.copy(busy = false, requested = true) }
                .onFailure { state = state.copy(busy = false, error = ACTION_ERROR) }
        }
    }

    private fun loadJoinRequests(group: Group) {
        if (group.role != "owner" || !group.canRequestJoin) {
            state = state.copy(joinRequests = emptyList())
            return
        }
        viewModelScope.launch {
            runCatching { offers.joinRequests(groupId) }
                .onSuccess { state = state.copy(joinRequests = it) }
        }
    }

    fun answerJoinRequest(requestId: String, accept: Boolean) {
        if (state.busy) return
        viewModelScope.launch {
            state = state.copy(busy = true, error = null)
            runCatching {
                offers.answerJoinRequest(requestId, accept)
                repository.get(groupId)
            }.onSuccess { group ->
                state = state.copy(
                    group = group,
                    busy = false,
                    joinRequests = state.joinRequests.filterNot { it.id == requestId },
                )
            }.onFailure { state = state.copy(busy = false, error = ACTION_ERROR) }
        }
    }

    fun toggleMute() {
        val group = state.group ?: return
        membershipAction { repository.setMuted(groupId, !group.feedMuted) }
    }

    // Owner-only: drop a member, then refresh so the members list reflects it.
    fun removeMember(userId: String) = membershipAction { repository.removeMember(groupId, userId) }

    /** Hand the space to another member. Goes through [membershipAction] like
     *  every other membership change, which reloads afterwards — and reloading
     *  is not optional here: `role` is what just changed, and every owner
     *  control on this screen reads it. */
    fun transferOwnership(userId: String) =
        membershipAction { repository.transferOwnership(groupId, userId) }

    // Runs a membership change, then reloads the full detail (to refresh members).
    private fun membershipAction(action: suspend () -> Unit) {
        if (state.busy) return
        viewModelScope.launch {
            state = state.copy(busy = true, error = null)
            runCatching {
                action()
                repository.get(groupId)
            }.onSuccess { group -> state = state.copy(group = group, busy = false) }
                .onFailure { state = state.copy(busy = false, error = ACTION_ERROR) }
        }
    }

    // Leaving a private group makes it unreadable, so update locally instead of reloading.
    fun leave() {
        val group = state.group ?: return
        if (state.busy) return
        viewModelScope.launch {
            state = state.copy(busy = true, error = null)
            runCatching { repository.leave(groupId) }
                .onSuccess {
                    state = state.copy(
                        group = group.copy(
                            isMember = false,
                            role = null,
                            feedMuted = false,
                            memberCount = (group.memberCount - 1).coerceAtLeast(0),
                        ),
                        busy = false,
                    )
                }
                .onFailure { state = state.copy(busy = false, error = ACTION_ERROR) }
        }
    }

    // Owner-only: delete the group (server rejects non-owners). On success the
    // caller navigates away — the group no longer exists to return to.
    fun deleteGroup(onDeleted: () -> Unit) {
        if (state.busy) return
        viewModelScope.launch {
            state = state.copy(busy = true, error = null)
            runCatching { repository.delete(groupId) }
                .onSuccess { onDeleted() }
                .onFailure { state = state.copy(busy = false, error = ACTION_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load this group. Try again."
        const val ACTION_ERROR = "That didn't work. Try again."
    }
}
