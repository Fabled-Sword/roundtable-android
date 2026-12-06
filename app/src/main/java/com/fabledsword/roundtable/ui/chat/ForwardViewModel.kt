package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.roomTitle
import com.fabledsword.roundtable.chat.sortRooms
import com.fabledsword.roundtable.models.wire.ChatRoom
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ForwardUiState(
    val rooms: List<ChatRoom> = emptyList(),
    val loading: Boolean = true,
    val sending: Boolean = false,
    val error: String? = null,
)

/**
 * Where a forwarded message goes.
 *
 * Its own model rather than more of ChatRoomViewModel, which is at detekt's
 * function ceiling — and the split is honest: that one owns a room's timeline,
 * this one owns a list of every OTHER room you could put something in.
 *
 * It sends only the message's id. Who said it, where, when and the words are
 * filled in by the server from the row (chat/forwards.py), because a quotation
 * this client could compose would be one anybody could forge.
 */
@HiltViewModel
class ForwardViewModel @Inject constructor(
    private val repository: ChatRepository,
    authStore: AuthStore,
    auth: AuthController,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    val selfId: String? = auth.currentUser()?.id

    var state by mutableStateOf(ForwardUiState())
        private set

    var filter by mutableStateOf("")
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            runCatching { repository.rooms() }
                .onSuccess { state = state.copy(rooms = sortRooms(it), loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    // Named for the event, not the field: `setFilter` would collide on the JVM
    // with the `filter` property's own generated setter. The rest of the app's
    // models say `onQueryChange` for the same reason.
    fun onFilterChange(text: String) {
        filter = text
    }

    /** The rooms worth offering, in the rail's own order so the list you pick
     *  from is arranged like the list you navigate. */
    fun matches(): List<ChatRoom> {
        val query = filter.trim()
        if (query.isEmpty()) return state.rooms
        return state.rooms.filter { roomTitle(it, selfId).contains(query, ignoreCase = true) }
    }

    /** Send [messageId] to [room], then hand back the room's name to say so. */
    fun forward(messageId: String, room: ChatRoom, onSent: (String) -> Unit) {
        if (state.sending) return
        state = state.copy(sending = true, error = null)
        viewModelScope.launch {
            runCatching { repository.send(room.id, text = "", forwardMessageId = messageId) }
                .onSuccess {
                    state = state.copy(sending = false)
                    onSent(roomTitle(room, selfId))
                }
                .onFailure { state = state.copy(sending = false, error = SEND_ERROR) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load your conversations."
        const val SEND_ERROR = "Couldn't forward that. Try again."
    }
}
