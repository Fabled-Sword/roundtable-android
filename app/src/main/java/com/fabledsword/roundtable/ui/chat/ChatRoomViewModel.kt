package com.fabledsword.roundtable.ui.chat

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.blocks.BlockRegistry
import com.fabledsword.roundtable.blocks.maskedFor
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.ChatUnread
import com.fabledsword.roundtable.chat.MentionsRepository
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.RealtimeEvent
import com.fabledsword.roundtable.chat.sendViewing
import com.fabledsword.roundtable.chat.ReactionUpdate
import com.fabledsword.roundtable.chat.RoomPresence
import com.fabledsword.roundtable.chat.applyPostThread
import com.fabledsword.roundtable.chat.applyReactionFrame
import com.fabledsword.roundtable.chat.markMessageRemoved
import com.fabledsword.roundtable.chat.replaceMessage
import com.fabledsword.roundtable.chat.setMessagePinned
import com.fabledsword.roundtable.chat.upsertMessage
import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.feed.toggleReactionLocally
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.MentionItem
import com.fabledsword.roundtable.nav.ChatRoomView
import com.fabledsword.roundtable.share.ShareInbox
import com.fabledsword.roundtable.store.MessageStore
import com.fabledsword.roundtable.store.Outbox
import com.fabledsword.roundtable.store.PendingUploads
import com.fabledsword.roundtable.store.DraftStore
import com.fabledsword.roundtable.store.reconcile
import com.fabledsword.roundtable.util.picturesCovered
import com.fabledsword.roundtable.util.withPicturesCovered
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChatRoomUiState(
    // Newest-first — rendered with a reversed layout so the newest sits at the bottom.
    val messages: List<ChatMessage> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
    // Composer
    val draft: String = "",
    val sending: Boolean = false,
    val sendError: String? = null,
    val replyingTo: ChatMessage? = null,
    val editing: ChatMessage? = null,
    // Where reading stopped when this room was opened — the anchor for the
    // "New" line. Captured once, before the open marks the room read.
    val unreadAt: String? = null,
    // Presence
    val typingLabel: String? = null,
    val seenLabel: String? = null,
    val lastOwnMessageId: String? = null,
    // Whether the viewer may pin/unpin in this room.
    val canModerate: Boolean = false,
    // Ids of messages this device is still holding. Keyed by client id, which is
    // what a not-yet-sent message uses as its id.
    val pending: Set<String> = emptySet(),
    val failed: Set<String> = emptySet(),
    // Client id -> our copy of a queued picture, so the transcript can show what
    // is being sent rather than an empty row with a caption under it.
    val pendingImages: Map<String, String> = emptyMap(),
    // Client id -> the name of a queued file. A file has nothing to show while
    // it waits — no thumbnail, no preview — so its name is the whole of what the
    // transcript can honestly display until the server has it.
    val pendingFiles: Map<String, String> = emptyMap(),
    // What the `@` picker is currently offering, and who has actually been
    // picked. The second list is the one that becomes mention nodes: typing a
    // name by hand sends plain text, because a ping nobody chose is worse than
    // one that needed a tap.
    val mentionResults: List<MentionItem> = emptyList(),
    val mentions: List<MentionItem> = emptyList(),
    // What the + button picked, waiting on Send. Null almost always.
    val attachment: DraftAttachment? = null,
)

/**
 * A picture or file chosen but not yet sent.
 *
 * Picking does not send: + sits beside the text field under a thumb, and a
 * stray tap would post a file to a room with no confirmation and no undo.
 * Holding it here makes a mistouch a non-event.
 *
 * The picker's [uri] is held rather than copied. Copying at pick time would
 * mean a file on disk for every attachment ever abandoned, and nothing to
 * reclaim them — the same leak shape as the orphaned avatar renditions. The
 * copy still happens at send, where the client id it is keyed by exists and
 * where its failure already has a message.
 *
 * [name] is set for files and null for pictures: a picture shows itself, and a
 * file has nothing to show but what it is called.
 */
data class DraftAttachment(val uri: String, val name: String?) {
    val isFile: Boolean get() = name != null
}

/** How the composer's next submit is interpreted. */
/** Our own message comes back over the socket as well as in the send response,
 *  and whichever arrives first drops the local copy, or the transcript briefly
 *  shows both. Any other frame leaves the state as it is. */
internal fun ChatRoomUiState.withOwnEcho(event: RealtimeEvent): ChatRoomUiState {
    val fresh = (event as? RealtimeEvent.MessageNew)?.message ?: return this
    return fresh.clientId?.let { clientId ->
        copy(messages = reconcile(messages, fresh), pending = pending - clientId, failed = failed - clientId)
    } ?: this
}

sealed interface ComposerMode {
    data object Fresh : ComposerMode

    data class Reply(val message: ChatMessage) : ComposerMode

    data class Edit(val message: ChatMessage) : ComposerMode
}

/** Message history + composer for one room, kept live over the shared WebSocket, with
 *  per-message actions: reply, edit, delete, react, and (for moderators) pin. */
@HiltViewModel
class ChatRoomViewModel @Inject constructor(
    private val repository: ChatRepository,
    private val realtime: RealtimeClient,
    private val reactionsRepo: ReactionsRepository,
    private val chatUnread: ChatUnread,
    private val store: MessageStore,
    private val outbox: Outbox,
    private val blocks: BlockRegistry,
    private val uploads: PendingUploads,
    private val mentionsRepo: MentionsRepository,
    private val drafts: DraftStore,
    private val shares: ShareInbox,
    authStore: AuthStore,
    private val auth: AuthController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    val selfId: String? = auth.currentUser()?.id
    private val isAdmin: Boolean = auth.currentUser()?.isAdmin == true
    private val route = savedStateHandle.toRoute<ChatRoomView>()
    val roomId: String = route.roomId
    // Blank when a notification opened this room: a link knows the room, not
    // what it is called. Filled from the room list below rather than left empty
    // in the top bar.
    var title by mutableStateOf(route.title)
        private set
    /** The message a mention was about, when the link named one. */
    val targetMessageId: String? = route.messageId
    private var cursor: String? = null

    // Presence inputs folded into the visible labels; not themselves UI state.
    private val presence = RoomPresence()

    // The holder is what gets shared with [composer]; `state` is the same object
    // read and written through a property, so the screen's `viewModel.state` and
    // every `state = state.copy(…)` in here are unchanged.
    private val stateHolder = mutableStateOf(ChatRoomUiState())
    var state: ChatRoomUiState
        get() = stateHolder.value
        private set(value) {
            stateHolder.value = value
        }

    /** The composer's own actions — draft, reply/edit, send, send a picture.
     *  Reading a room and writing to it are different jobs; see
     *  [RoomComposerActions].
     *
     *  `internal` because the type is — a public property may not expose an
     *  internal type — and the only callers are this module's chat screens. */
    internal val composer = RoomComposerActions(
        scope = viewModelScope,
        stateHolder = stateHolder,
        roomId = roomId,
        repository = repository,
        store = store,
        outbox = outbox,
        uploads = uploads,
        mentions = mentionsRepo,
        auth = auth,
        // The throttle lives with RoomPresence, which is this class's to own.
        onTyping = { if (presence.shouldSendTyping(System.currentTimeMillis())) realtime.sendTyping(roomId) },
        onChanged = ::recomputePresence,
    )

    init {
        // Show what this device already has, immediately — a room opened offline
        // reads its last transcript instead of an error, and a room opened online
        // is populated before the request comes back. Guarded on the list still
        // being empty, because the fetch can win this race and its answer is the
        // fresher one.
        viewModelScope.launch {
            val cached = runCatching { store.cached(roomId) }.getOrDefault(emptyList())
            if (cached.isNotEmpty() && state.messages.isEmpty()) {
                state = state.copy(
                    messages = cached.map { it.message },
                    loading = false,
                    // Restored, not recomputed: a message still owed to the
                    // server has to look that way after a restart, or it reads
                    // as sent and nobody knows to worry about it.
                    pending = cached.filter { it.pending }.map { it.message.id }.toSet(),
                    failed = cached.filter { it.failed }.map { it.message.id }.toSet(),
                    // A queued PICTURE restores its own copy so the transcript
                    // shows it; a queued FILE restores its name, which is all it
                    // ever had. Same column on disk, told apart by the name.
                    pendingImages = cached.mapNotNull { stored ->
                        stored.localImage
                            ?.takeIf { stored.localFileName == null }
                            ?.let { stored.message.id to it }
                    }.toMap(),
                    pendingFiles = cached.mapNotNull { stored ->
                        stored.localFileName?.let { stored.message.id to it }
                    }.toMap(),
                )
                recomputePresence()
            }
        }
        // What they were typing when they last left. Only into an empty
        // composer: a restored draft must never overwrite something the member
        // has already started saying in this session (the cached-transcript
        // launch above can win this race).
        //
        // Something shared from another app joins it: its words after the
        // draft's, its picture or file attached, nothing sent until they send.
        viewModelScope.launch {
            val shared = shares.take(roomId)
            val saved = listOfNotNull(drafts.load(roomId).ifBlank { null }, shared?.text).joinToString("\n")
            if (saved.isNotBlank() && state.draft.isBlank()) state = state.copy(draft = saved)
            shared?.uri?.let { composer.attach(Uri.parse(it), asFile = !shared.isImage) }
        }
        // Keep it. snapshotFlow rather than a hook on the composer: the draft is
        // Compose state, so this watches the thing itself rather than trusting
        // every path that writes it to remember to report. Debounced because
        // each write is a disk edit and a draft one second stale is a draft
        // nobody notices losing.
        viewModelScope.launch {
            snapshotFlow { state.draft }
                // Blank is written at once, everything else on a delay: a draft
                // clears because the message was SENT, and 800ms later is long
                // enough for a kill to restore something already said.
                .debounce { text -> if (text.isBlank()) 0L else DRAFT_SAVE_MS }
                .collect { text -> drafts.save(roomId, text) }
        }
        load()
        // Room meta (members, role), the unread boundary, then the read mark —
        // in that order, and in ONE coroutine. Marking read advances
        // last_read_at, so a racing fetch would return "just now" and the "New"
        // line would have nothing to anchor to.
        viewModelScope.launch {
            runCatching { repository.rooms() }.onSuccess { rooms ->
                val mine = rooms.firstOrNull { it.id == roomId }
                presence.room = mine
                state = state.copy(unreadAt = mine?.lastReadAt)
                if (title.isBlank()) title = mine?.name ?: "Conversation"
            }
            runCatching { repository.receipts(roomId) }.onSuccess { presence.seedReceipts(it) }
            state = state.copy(canModerate = presence.room?.role == "admin" || isAdmin)
            recomputePresence()
            runCatching { repository.markRead(roomId) }
            chatUnread.refresh() // the badge won't hear our own read otherwise.
        }
        // Collecting keeps the shared socket connected for as long as the room is open.
        viewModelScope.launch { realtime.events.collect(::onRealtime) }
        // Reactions ride their own channel (a post has no room), so they are
        // collected separately rather than in onRealtime.
        viewModelScope.launch { realtime.reactions.collect(::onReaction) }
        // Nothing is cached on this device: the transcript is in-memory state from
        // one REST call, and anything that arrives while the socket is down is
        // simply never seen by an open room. That was survivable when a drop meant
        // a two-second gap. It isn't now the reconnect backs off to minutes — so
        // coming back up is the cue to refetch, and skipping the very first emission
        // avoids reloading what init() just loaded.
        viewModelScope.launch {
            realtime.connected.drop(1).distinctUntilChanged().collect { up -> if (up) load() }
        }
        // The outbox reports what it managed to hand over. Swapping the local
        // copy for the server's is what moves the message from "on its way" to
        // its real place in the transcript — by the server's clock, not the
        // clock it was typed on.
        viewModelScope.launch {
            outbox.sent.collect { message ->
                if (message.roomId != roomId) return@collect
                state = state.copy(
                    messages = reconcile(state.messages, message),
                    pending = state.pending - (message.clientId ?: ""),
                    failed = state.failed - (message.clientId ?: ""),
                    // The server's copy carries the real attachment now, so the
                    // stand-ins go with the pending row that held them.
                    pendingImages = state.pendingImages - (message.clientId ?: ""),
                    pendingFiles = state.pendingFiles - (message.clientId ?: ""),
                )
                recomputePresence()
            }
        }
        viewModelScope.launch {
            outbox.failed.collect { clientId ->
                state = state.copy(pending = state.pending - clientId, failed = state.failed + clientId)
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = state.messages.isEmpty(), error = null)
            runCatching { repository.messages(roomId, null) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    state = state.copy(messages = page.items, loading = false, endReached = page.nextCursor == null)
                    recomputePresence()
                    // Write-through: the store follows what was fetched rather
                    // than driving the screen. Keeping the in-memory list as the
                    // thing the UI renders leaves pagination and the realtime
                    // handlers exactly as they were.
                    runCatching { store.putServerMessages(roomId, page.items) }
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** Whether the socket is up — [ViewingRoomEffect] re-announces on each
     *  reconnect, because the server forgets who is looking when one drops. */
    val connected: StateFlow<Boolean> = realtime.connected

    /** Say whether this room is on screen, so the server can tell an interruption
     *  worth making from one about something already seen. [ViewingRoomEffect]
     *  owns when the answer changes; this is only how it is said. */
    fun announceViewing(open: Boolean) = realtime.sendViewing(roomId.takeIf { open })

    fun deleteMessage(message: ChatMessage) {
        viewModelScope.launch {
            runCatching { repository.delete(message.id) }
                .onSuccess {
                    state = state.copy(messages = markMessageRemoved(state.messages, message.id))
                    recomputePresence()
                }
        }
    }

    /** Somebody else reacted to a message in this room (or we did, on another
     *  device). The frame carries counts and no `you` — see applyReactionFrame
     *  for who answers that. Matched by message id: an id is unique across
     *  rooms, so there is nothing to filter by room here. */
    private fun onReaction(update: ReactionUpdate) {
        if (update.targetType != ReactionTarget.MESSAGE) return
        val current = state.messages.firstOrNull { it.id == update.targetId }
        if (current != null) {
            val merged = current.copy(reactions = applyReactionFrame(current.reactions, update, selfId))
            state = state.copy(messages = replaceMessage(state.messages, merged))
        }
    }

    fun react(message: ChatMessage, emoji: String) {
        // Optimistic, then reconciled against the response. The frame the server
        // broadcasts arrives here too, but a reaction should land under the
        // finger that pressed it rather than after a round trip.
        val optimistic = message.copy(reactions = toggleReactionLocally(message.reactions, emoji))
        state = state.copy(messages = replaceMessage(state.messages, optimistic))
        viewModelScope.launch {
            // On a refusal the optimistic chip comes back off — a gold star
            // with none left in the hand is the expected one, and leaving it
            // lit would claim a star the server never recorded.
            val result = runCatching { reactionsRepo.toggle(ReactionTarget.MESSAGE, message.id, emoji) }
            val current = state.messages.firstOrNull { it.id == message.id } ?: return@launch
            val reactions = result.getOrNull()?.reactions ?: message.reactions
            state = state.copy(messages = replaceMessage(state.messages, current.copy(reactions = reactions)))
        }
    }

    /**
     * Cover or uncover the pictures in one of your own messages.
     *
     * An edit of the DOCUMENT, not of the words: `spoiler` is an attribute on
     * the image node rather than an inline mark, so nothing the composer can
     * type reaches it. The paragraphs are handed back exactly as stored, which
     * is why this does not go through the text path — see util/EditedBody.kt.
     */
    fun toggleCover(message: ChatMessage) {
        val next = withPicturesCovered(message.bodyJson, !picturesCovered(message.bodyJson)) ?: return
        viewModelScope.launch {
            runCatching { repository.editDoc(message.id, next) }
                .onSuccess { updated ->
                    state = state.copy(messages = replaceMessage(state.messages, updated))
                }
        }
    }

    fun loadOlder() {
        val next = cursor
        if (next == null || state.loadingMore || state.endReached) return
        viewModelScope.launch {
            state = state.copy(loadingMore = true)
            runCatching { repository.messages(roomId, next) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    state = state.copy(
                        messages = state.messages + page.items,
                        loadingMore = false,
                        endReached = page.nextCursor == null,
                    )
                    // Older pages are cached too: scrolling back once means the
                    // next cold start opens where you left off, not at the tail.
                    runCatching { store.putServerMessages(roomId, page.items) }
                }
                .onFailure { state = state.copy(loadingMore = false) }
        }
    }

    /**
     * Where [messageId] sits in the transcript, loading history first if it is
     * not here yet. -1 when it cannot be reached.
     *
     * One request, not a walk back: `until` asks the server to read down to that
     * message. The server bounds how far that goes, and a -1 is what lets the
     * caller SAY so — a jump that scrolls nowhere is worse than one that admits
     * it can't. Already-loaded is the common case (a reply usually answers
     * something a screen or two up) and costs nothing.
     *
     * Returns the index rather than a boolean so the answer is read off state as
     * it is NOW. A caller that fetched first and then looked in its own captured
     * copy of the message list would be searching the list from before the
     * fetch, and would never find what it just asked for.
     */
    suspend fun locate(messageId: String): Int {
        val next = cursor
        if (state.messages.none { it.id == messageId } && next != null) {
            val page = runCatching { repository.messages(roomId, next, messageId) }.getOrNull()
            if (page != null) {
                cursor = page.nextCursor
                state = state.copy(
                    messages = state.messages + page.items,
                    endReached = page.nextCursor == null,
                )
                runCatching { store.putServerMessages(roomId, page.items) }
            }
        }
        return state.messages.indexOfFirst { it.id == messageId }
    }

    private fun onRealtime(event: RealtimeEvent) {
        // Everything that changes a message is worth storing, or a restart shows
        // a transcript frozen at the last fetch. Fire-and-forget: a cache write
        // that fails costs a refetch, never a message.
        (event as? RealtimeEvent.MessageNew)?.let { fresh ->
            viewModelScope.launch { runCatching { store.putServerMessages(roomId, listOf(fresh.message)) } }
        }
        state = state.withOwnEcho(event)
        if (event.roomId != roomId) return
        when (event) {
            is RealtimeEvent.MessageNew -> {
                // One payload reaches the whole room, so this is the only place
                // a blocked author can be filtered out of a LIVE message —
                // everything served over HTTP is already filtered for whoever
                // asked for it.
                state = state.copy(
                    messages = upsertMessage(state.messages, event.message.maskedFor(blocks)),
                )
                viewModelScope.launch {
                    runCatching { repository.markRead(roomId) }
                    chatUnread.refresh()
                }
                recomputePresence()
            }
            is RealtimeEvent.MessageEdited -> {
                state = state.copy(
                    messages = replaceMessage(state.messages, event.message.maskedFor(blocks)),
                )
                recomputePresence()
            }
            is RealtimeEvent.MessageDeleted -> {
                state = state.copy(messages = markMessageRemoved(state.messages, event.messageId))
                recomputePresence()
            }
            is RealtimeEvent.Typing ->
                if (event.userId != selfId) {
                    presence.track(event.userId, viewModelScope, ::recomputePresence)
                }
            is RealtimeEvent.ReadReceipt -> {
                presence.recordReceipt(event.userId, event.lastReadAt)
                recomputePresence()
            }
            is RealtimeEvent.MessagePinned ->
                state = state.copy(
                    messages = replaceMessage(state.messages, event.message.maskedFor(blocks)),
                )
            is RealtimeEvent.MessageUnpinned ->
                state = state.copy(messages = setMessagePinned(state.messages, event.messageId, false))
            // The change was too big for the socket, so refetch instead of patch —
            // the same move as reconnect, because both mean "frames didn't carry
            // the state". Reading what just loaded mirrors the MessageNew branch:
            // the room is open, so whatever arrived is being looked at.
            is RealtimeEvent.RoomRefresh -> {
                load()
                viewModelScope.launch {
                    runCatching { repository.markRead(roomId) }
                    chatUnread.refresh()
                }
            }
            // Handled by SoundboardViewModel, which plays it. Named rather than
            // swept up by an `else` on purpose: an exhaustive `when` over a
            // sealed interface is what makes the compiler point at every screen
            // that needs to think about a new frame — which is exactly how this
            // branch got written.
            is RealtimeEvent.Soundboard -> Unit
            is RealtimeEvent.PostThread -> state = state.copy(messages = applyPostThread(state.messages, event))
        }
    }

    private fun recomputePresence() {
        val labels = presence.labels(state.messages, selfId)
        state = state.copy(
            typingLabel = labels.typing,
            seenLabel = labels.seen,
            lastOwnMessageId = labels.lastOwnMessageId,
        )
    }

    private companion object {
        // Long enough to coalesce typing, short enough that a kill costs at most
        // a sentence.
        const val DRAFT_SAVE_MS = 800L
        const val LOAD_ERROR = "Couldn't load messages. Try again."
    }
}
