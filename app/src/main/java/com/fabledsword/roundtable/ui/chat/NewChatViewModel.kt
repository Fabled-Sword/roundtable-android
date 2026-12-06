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

/** Where to navigate once a DM is created (or found). */
data class OpenRoom(val roomId: String, val title: String)

data class NewChatUiState(
    val query: String = "",
    val results: List<Author> = emptyList(),
    val searching: Boolean = false,
    val creating: Boolean = false,
    val error: String? = null,
    val open: OpenRoom? = null,
)

/** Member search → open a DM. The list debounces the directory search; picking a
 *  member find-or-creates the DM and surfaces [OpenRoom] for the screen to navigate. */
@HiltViewModel
class NewChatViewModel @Inject constructor(
    private val members: MemberRepository,
    private val roomsRepository: ChatRoomsRepository,
    authStore: AuthStore,
    auth: AuthController,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    private val selfId: String? = auth.currentUser()?.id

    var state by mutableStateOf(NewChatUiState())
        private set

    private val search = MemberSearch(members, viewModelScope)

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

    fun createDm(member: Author) {
        if (state.creating) return
        state = state.copy(creating = true, error = null)
        viewModelScope.launch {
            runCatching { roomsRepository.createDm(member.id) }
                .onSuccess { room ->
                    val title = member.displayName.ifBlank { "@${member.handle}" }
                    state = state.copy(creating = false, open = OpenRoom(room.id, title))
                }
                .onFailure { state = state.copy(creating = false, error = CREATE_ERROR) }
        }
    }

    /** Clear the navigation signal once the screen has consumed it. */
    fun consumeOpen() {
        state = state.copy(open = null)
    }

    private companion object {
        const val CREATE_ERROR = "Couldn't start the chat. Try again."
    }
}
