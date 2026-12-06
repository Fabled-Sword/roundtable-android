package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.ChatRoomsRepository
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.users.MemberRepository
import com.fabledsword.roundtable.users.MemberSearch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NewGroupUiState(
    val name: String = "",
    val query: String = "",
    val results: List<Author> = emptyList(),
    val selected: List<Author> = emptyList(),
    val searching: Boolean = false,
    val creating: Boolean = false,
    val error: String? = null,
    val open: OpenRoom? = null,
) {
    val canCreate: Boolean get() = name.isNotBlank() && !creating
}

/** Name a standing room and pick its members (directory search, self excluded and
 *  auto-added as the admin creator). Creating it surfaces [OpenRoom] to navigate. */
@HiltViewModel
class NewGroupViewModel @Inject constructor(
    private val members: MemberRepository,
    private val roomsRepository: ChatRoomsRepository,
    authStore: AuthStore,
    auth: AuthController,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    private val selfId: String? = auth.currentUser()?.id

    var state by mutableStateOf(NewGroupUiState())
        private set

    private val search = MemberSearch(members, viewModelScope)

    fun onNameChange(value: String) {
        state = state.copy(name = value, error = null)
    }

    fun onQueryChange(value: String) {
        state = state.copy(query = value, error = null)
        search.onQuery(value, onSearching = { state = state.copy(searching = true) }) { found ->
            state = if (found == null) {
                state.copy(searching = false, error = MemberSearch.ERROR)
            } else {
                state.copy(results = found.filterNot { it.id == selfId }, searching = false)
            }
        }
    }

    fun toggleMember(member: Author) {
        val selected = if (state.selected.any { it.id == member.id }) {
            state.selected.filterNot { it.id == member.id }
        } else {
            state.selected + member
        }
        state = state.copy(selected = selected)
    }

    fun create() {
        if (!state.canCreate) return
        state = state.copy(creating = true, error = null)
        val name = state.name.trim()
        viewModelScope.launch {
            runCatching { roomsRepository.createStanding(name, state.selected.map { it.id }) }
                .onSuccess { room ->
                    state = state.copy(creating = false, open = OpenRoom(room.id, room.name ?: name))
                }
                .onFailure { state = state.copy(creating = false, error = CREATE_ERROR) }
        }
    }

    /** Clear the navigation signal once the screen has consumed it. */
    fun consumeOpen() {
        state = state.copy(open = null)
    }

    private companion object {
        const val CREATE_ERROR = "Couldn't create the room. Try again."
    }
}
