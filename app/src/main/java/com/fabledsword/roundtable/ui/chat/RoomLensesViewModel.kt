package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.RealtimeEvent
import com.fabledsword.roundtable.feed.PollsRepository
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.PollPromoteRequest
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.nav.ChatRoomView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RoomLensesUiState(
    val pinned: List<ChatMessage> = emptyList(),
    // Poll state after the viewer acted on it (voted, closed it, put it on the
    // calendar), keyed by the message that asked. The authority for any poll the
    // viewer has touched — see [RoomLensesViewModel.pollFor].
    val polls: Map<String, PollSummary> = emptyMap(),
    // Messages whose poll the viewer has re-opened after answering. View state,
    // never sent: looking again must not cost them their vote.
    val expandedPolls: Set<String> = emptySet(),
    // Gathered replies, keyed by the message they answer. Absent = never asked
    // for; present-and-empty = asked, and they have since been deleted.
    val replies: Map<String, List<ChatMessage>> = emptyMap(),
    val openThreads: Set<String> = emptySet(),
    val loadingThreads: Set<String> = emptySet(),
)

/** Something the viewer does to a poll. Closing and promoting are the asker's
 *  alone; the server refuses them from anyone else. */
sealed interface PollAction {
    data class Vote(val optionIds: List<String>) : PollAction
    data object Close : PollAction
    data class Promote(val request: PollPromoteRequest) : PollAction
}

/**
 * The ways of reading a room's messages that are not the timeline: the pinned
 * rail, poll votes, and a message's gathered replies.
 *
 * Each is a LENS — the project's own word for this, used by both the promotions
 * endpoint and `list_replies`. Nothing here is a second copy of a conversation:
 * a pinned message is still in the timeline, a reply is still in the timeline,
 * and this only offers another way to come at them.
 *
 * A second ViewModel on the same nav entry rather than more state on
 * [ChatRoomViewModel], which sits exactly at detekt's 11-function ceiling. The
 * split is honest regardless: that one owns the timeline, this owns the lenses
 * over it. Both read the same room id from the shared nav entry.
 *
 * A voted poll is held here, not written back into the timeline's message list,
 * so there is one authority for it rather than two copies that can disagree.
 */
@HiltViewModel
class RoomLensesViewModel @Inject constructor(
    private val chat: ChatRepository,
    private val polls: PollsRepository,
    realtime: RealtimeClient,
    auth: AuthController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val roomId: String = savedStateHandle.toRoute<ChatRoomView>().roomId

    /** Who is reading: a poll's close and calendar controls are shown only on
     *  the viewer's own polls. */
    val selfId: String? = auth.currentUser()?.id

    var state by mutableStateOf(RoomLensesUiState())
        private set

    init {
        loadPinned()
        viewModelScope.launch {
            realtime.events.collect { event ->
                if (event.roomId == roomId) onRealtime(event)
            }
        }
    }

    fun loadPinned() {
        viewModelScope.launch {
            // Failing soft: the rail is an aid, and an error banner above the
            // conversation would cost more than the pins are worth.
            runCatching { chat.pinned(roomId) }
                .onSuccess { state = state.copy(pinned = it) }
        }
    }

    /** Pin or unpin [message] (moderators only).
     *
     *  Nothing is written back to the timeline here: the server broadcasts the
     *  pin to every member including whoever flipped it, and the room view model
     *  already folds that event into its message list. An optimistic local write
     *  would be a second, racier copy of the same update — and it would be wrong
     *  for a SCHEDULED pin, which the server deliberately broadcasts as unpinned
     *  until its window opens.
     */
    fun togglePin(message: ChatMessage) {
        viewModelScope.launch {
            runCatching { chat.pin(message.id, !message.pinned) }
                .onSuccess { loadPinned() }
        }
    }

    /** The live poll for [message] — the viewer's own vote if they have cast one,
     *  otherwise whatever the message arrived with. */
    fun pollFor(message: ChatMessage): PollSummary? = state.polls[message.id] ?: message.poll

    /** Vote on, close, or promote the poll [message] asked. [onDone] hears
     *  whether it worked, for a dialog that stays open to say it didn't. */
    fun act(message: ChatMessage, pollId: String, action: PollAction, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                when (action) {
                    is PollAction.Vote -> polls.vote(pollId, action.optionIds)
                    PollAction.Close -> polls.close(pollId)
                    is PollAction.Promote -> polls.promote(pollId, action.request)
                }
            }
                .onSuccess { updated -> state = state.copy(polls = state.polls + (message.id to updated)) }
                .also { onDone(it.isSuccess) }
        }
    }

    /** Re-open a poll you've already answered, without retracting the answer. */
    fun expandPoll(messageId: String) {
        state = state.copy(expandedPolls = state.expandedPolls + messageId)
    }

    /**
     * Whether [message]'s poll should be folded to a one-line summary.
     *
     * Folded once you've answered an OPEN poll: the ask is what needed to be
     * unmissable, not your own answer. A CLOSED one stays open — the result is
     * the point of having asked. `youVoted` is derived from the vote itself, so
     * retracting one un-folds this with no stored dismissal to go stale.
     */
    fun isPollFolded(message: ChatMessage): Boolean {
        val poll = pollFor(message) ?: return false
        return poll.youVoted && !poll.isClosed && message.id !in state.expandedPolls
    }

    /** Gather (or hide) the replies quoting [messageId]. Fetched once and kept:
     *  collapsing is a view decision, not a reason to forget them. */
    fun toggleThread(messageId: String) {
        if (messageId in state.openThreads) {
            state = state.copy(openThreads = state.openThreads - messageId)
            return
        }
        state = state.copy(openThreads = state.openThreads + messageId)
        if (state.replies.containsKey(messageId)) return
        state = state.copy(loadingThreads = state.loadingThreads + messageId)
        viewModelScope.launch {
            runCatching { chat.replies(messageId) }
                .onSuccess { items -> state = state.copy(replies = state.replies + (messageId to items)) }
                // Close it again rather than leave an open thread that will
                // never fill — the toggle is then a retry.
                .onFailure { state = state.copy(openThreads = state.openThreads - messageId) }
            state = state.copy(loadingThreads = state.loadingThreads - messageId)
        }
    }

    private fun onRealtime(event: RealtimeEvent) {
        when (event) {
            // Pins change without a page reload: a moderator pins or unpins, or
            // a pinned poll's clock runs out.
            is RealtimeEvent.MessagePinned, is RealtimeEvent.MessageUnpinned -> loadPinned()
            is RealtimeEvent.MessageNew -> {
                // Asking a poll pins server-side but broadcasts as a plain new
                // message, so the pin only shows up on a reload.
                if (event.message.pinned) loadPinned()
                // A new reply lands in the timeline on its own; an OPEN thread
                // has to be re-gathered or it silently goes stale mid-read.
                event.message.replyTo?.id
                    ?.takeIf { it in state.openThreads }
                    ?.let { regatherThread(it) }
            }
            // The nudge doesn't say what changed, and a pin is one of the
            // things it can be — refetch, same as the web's refreshRoom.
            is RealtimeEvent.RoomRefresh -> loadPinned()
            else -> Unit
        }
    }

    private fun regatherThread(parentId: String) {
        viewModelScope.launch {
            runCatching { chat.replies(parentId) }
                .onSuccess { items -> state = state.copy(replies = state.replies + (parentId to items)) }
        }
    }
}
