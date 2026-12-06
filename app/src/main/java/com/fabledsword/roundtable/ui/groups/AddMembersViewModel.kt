package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.groups.GroupOffersRepository
import com.fabledsword.roundtable.groups.GroupsRepository
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.nav.AddMembers
import com.fabledsword.roundtable.users.MemberRepository
import com.fabledsword.roundtable.users.MemberSearch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddMembersUiState(
    val query: String = "",
    val results: List<Author> = emptyList(),
    val searching: Boolean = false,
    val error: String? = null,
    // Invitations sent this session. Worth surfacing because the member list
    // won't change until people accept, so otherwise nothing appears to happen.
    val invitedCount: Int = 0,
)

/** Owner invites people to a space: debounced user search (excluding those
 *  already in it), tap to send an invitation.
 *
 *  An invitation is an OFFER, not a membership — the recipient decides, and
 *  nothing of the space reaches them until they accept. The old direct-add
 *  endpoint is gone precisely because it skipped that step. */
@HiltViewModel
class AddMembersViewModel @Inject constructor(
    private val groups: GroupsRepository,
    private val offers: GroupOffersRepository,
    private val members: MemberRepository,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    private val groupId: String = savedStateHandle.toRoute<AddMembers>().groupId

    // Ids already in the group (or just added) — filtered out of results.
    private val excluded = mutableSetOf<String>()
    private val search = MemberSearch(members, viewModelScope, minLength = 1)

    var state by mutableStateOf(AddMembersUiState())
        private set

    init {
        viewModelScope.launch {
            runCatching { groups.get(groupId) }
                .onSuccess { group -> excluded += group.members.map { it.id } }
        }
    }

    fun onQueryChange(value: String) {
        state = state.copy(query = value, error = null)
        search.onQuery(value, onSearching = { state = state.copy(searching = true) }) { found ->
            state = if (found == null) {
                state.copy(searching = false, error = MemberSearch.ERROR)
            } else {
                state.copy(results = found.filter { it.id !in excluded }, searching = false)
            }
        }
    }

    fun invite(userId: String) {
        excluded += userId
        state = state.copy(
            results = state.results.filterNot { it.id == userId },
            invitedCount = state.invitedCount + 1,
        )
        viewModelScope.launch {
            runCatching { offers.invite(groupId, userId) }
                .onFailure {
                    excluded -= userId
                    state = state.copy(
                        error = INVITE_ERROR,
                        invitedCount = (state.invitedCount - 1).coerceAtLeast(0),
                    )
                }
        }
    }

    private companion object {
        const val INVITE_ERROR = "Couldn't send that invitation. Try again."
    }
}
