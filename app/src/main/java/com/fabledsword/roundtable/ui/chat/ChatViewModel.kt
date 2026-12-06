package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.ChatRoomsRepository
import com.fabledsword.roundtable.chat.CollapsedSpacesStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.RealtimeEvent
import com.fabledsword.roundtable.chat.applyRealtime
import com.fabledsword.roundtable.chat.isSilenced
import com.fabledsword.roundtable.chat.sortRooms
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.voice.VoicePresence
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class ChatUiState(
    val rooms: List<ChatRoom> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

/** Lists the signed-in user's chat rooms (REST) and keeps them live: incoming
 *  messages bump the room to the top, refresh its preview, and accrue unread while
 *  the list is on screen. Reloads authoritative state on resume. */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val roomsRepository: ChatRoomsRepository,
    private val realtime: RealtimeClient,
    private val collapsedSpaces: CollapsedSpacesStore,
    authStore: AuthStore,
    auth: AuthController,
    presence: VoicePresence,
) : ViewModel() {

    /**
     * roomId → who is in that room's call right now.
     *
     * Straight through from the app-global [VoicePresence], which already keeps
     * this live for every room the viewer belongs to, in a call or not — the
     * same flow [VoiceCallViewModel] reads inside a room. The list was simply
     * the last place that could not say a call was happening.
     */
    val rosters: StateFlow<Map<String, List<VoiceParticipant>>> = presence.rosters

    val baseUrl: String? = authStore.baseUrl.value
    val selfId: String? = auth.currentUser()?.id

    var state by mutableStateOf(ChatUiState())
        private set

    /** Which spaces the list is keeping shut. Device-wide and persisted, not
     *  per-screen: collapsing a space you don't follow closely should still be
     *  collapsed tomorrow. */
    val collapsed: StateFlow<Set<String>> = collapsedSpaces.collapsed

    init {
        load()
        // Collecting keeps the shared socket connected while the Chat tab is on the
        // back stack, so the list stays live even from inside a room.
        viewModelScope.launch { realtime.events.collect(::onRealtime) }
        // Anything that arrived during a drop was never folded — the previews and
        // unread counts on screen are frozen at the moment the socket died. Coming
        // back up refetches; drop(1) skips the first open init's load() covered.
        viewModelScope.launch {
            realtime.connected.drop(1).distinctUntilChanged().collect { up -> if (up) load() }
        }
        // The mention count can only come from the server: a message frame is
        // broadcast to a whole room and cannot say which of its readers were
        // named in it. This nudge is sent per RECIPIENT, so it is the one live
        // signal that something here was for you. The plain unread pip needs
        // none of this — bumpForNew already has what that one takes.
        viewModelScope.launch { realtime.notifications.collect { load() } }
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = state.rooms.isEmpty(), error = null)
            runCatching { repository.rooms() }
                .onSuccess { state = state.copy(rooms = sortRooms(it), loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** Whether anything on this list is showing a mark. Mirrors what a row draws
     *  rather than summing raw counts — a silenced room asked not to be counted
     *  and shows no pip, and an action offering to clear a list with no marks on
     *  it would be offering to do nothing. */
    val hasUnread: Boolean
        get() = state.rooms.any { !isSilenced(it.notifyLevel) && it.unreadCount > 0 }

    /**
     * Clear every unread at once, handing back how many conversations went quiet
     * so the caller can say so out loud.
     *
     * Zeroed locally as well as on the server, so the list settles on the tap
     * rather than on the round trip. `lastReadAt` moves with the counts because
     * it is the boundary a room anchors its new-messages divider to — leave it
     * behind and the next room opened would draw a line above messages that were
     * just declared read.
     */
    fun markAllRead(onDone: (Int) -> Unit) {
        viewModelScope.launch {
            runCatching { roomsRepository.markAllRead() }.onSuccess { cleared ->
                val now = Instant.now().toString()
                state = state.copy(
                    rooms = sortRooms(
                        state.rooms.map {
                            it.copy(unreadCount = 0, mentionCount = 0, lastReadAt = now)
                        },
                    ),
                )
                onDone(cleared)
            }
        }
    }

    fun setNotifyLevel(room: ChatRoom, level: String) {
        viewModelScope.launch {
            runCatching { roomsRepository.setNotifyLevel(room.id, level) }
                .onSuccess { patchRoom(room.id) { it.copy(notifyLevel = level) } }
        }
    }

    fun togglePin(room: ChatRoom) {
        viewModelScope.launch {
            runCatching { roomsRepository.setPin(room.id, !room.pinned) }
                .onSuccess { patchRoom(room.id) { it.copy(pinned = !room.pinned) } }
        }
    }

    fun leave(room: ChatRoom) {
        viewModelScope.launch {
            runCatching { roomsRepository.leave(room.id) }
                .onSuccess { state = state.copy(rooms = state.rooms.filterNot { it.id == room.id }) }
        }
    }

    /** Move [room] one step up or down among the viewer's pinned rooms. */
    fun movePin(room: ChatRoom, up: Boolean) {
        val pinned = state.rooms.filter { it.pinned }.sortedBy { it.pinOrder ?: Int.MAX_VALUE }
        val index = pinned.indexOfFirst { it.id == room.id }
        val target = if (up) index - 1 else index + 1
        if (index < 0 || target < 0 || target >= pinned.size) return
        val reordered = pinned.toMutableList()
        reordered[index] = pinned[target]
        reordered[target] = room
        // Reassign pin order to the new sequence, then re-sort the whole list.
        val orderById = reordered.withIndex().associate { (i, r) -> r.id to i }
        val next = state.rooms.map { r -> orderById[r.id]?.let { r.copy(pinOrder = it) } ?: r }
        state = state.copy(rooms = sortRooms(next))
        viewModelScope.launch { runCatching { roomsRepository.reorderPins(reordered.map { it.id }) } }
    }

    fun toggleSpace(spaceId: String) = collapsedSpaces.toggle(spaceId)

    private fun patchRoom(roomId: String, transform: (ChatRoom) -> ChatRoom) {
        state = state.copy(rooms = sortRooms(state.rooms.map { if (it.id == roomId) transform(it) else it }))
    }

    private fun onRealtime(event: RealtimeEvent) {
        when (val next = applyRealtime(state.rooms, event, selfId)) {
            null -> load() // a message for a room we don't have yet — fetch the list.
            state.rooms -> Unit // event we don't fold (typing / read) — no change.
            else -> state = state.copy(rooms = next)
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load your chats. Try again."
    }
}
