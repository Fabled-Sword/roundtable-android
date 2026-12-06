package com.fabledsword.roundtable.ui.postdetail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.blocks.BlockRegistry
import com.fabledsword.roundtable.blocks.maskedFor
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.MentionsRepository
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.RealtimeEvent
import com.fabledsword.roundtable.chat.applyReactionFrame
import com.fabledsword.roundtable.chat.mentionRuns
import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.feed.toggleReactionLocally
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.MentionItem
import com.fabledsword.roundtable.nav.PostDetail
import com.fabledsword.roundtable.posts.PostsRepository
import com.fabledsword.roundtable.ui.chat.ComposerMode
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.mentionsIn
import com.fabledsword.roundtable.util.withMarkDelimiters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PostRepliesUiState(
    // Oldest first, as the conversation went.
    val replies: List<ChatMessage> = emptyList(),
    val replyCount: Int? = null,
    val cursor: String? = null,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val draft: String = "",
    val mode: ComposerMode = ComposerMode.Fresh,
    val mentions: List<MentionItem> = emptyList(),
    val mentionResults: List<MentionItem> = emptyList(),
    val sending: Boolean = false,
    val sendError: String? = null,
)

/**
 * The replies to one post, and the box to write one.
 *
 * Its own view model on the post's nav entry, beside [PostDetailViewModel]:
 * that one owns the post, this one owns the conversation under it, and each
 * stays under detekt's function ceiling.
 *
 * A reply is a message of the room the post came from, which is why sending
 * takes that room's id. It never shows in the room's channel.
 */
@HiltViewModel
class PostRepliesViewModel @Inject constructor(
    private val posts: PostsRepository,
    private val chat: ChatRepository,
    private val reactions: ReactionsRepository,
    private val mentionSearch: MentionsRepository,
    private val realtime: RealtimeClient,
    private val blocks: BlockRegistry,
    auth: AuthController,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val selfId: String? = auth.currentUser()?.id
    private val route: PostDetail = savedStateHandle.toRoute<PostDetail>()
    private val postId: String = route.postId

    /** The reply this screen was opened at, from a notification or a search
     *  hit, or null. The screen scrolls to it once it has loaded. */
    val jumpTo: String? = route.messageId
    private var searchJob: Job? = null

    var state by mutableStateOf(PostRepliesUiState())
        private set

    init {
        load()
        viewModelScope.launch {
            realtime.events.collect { event ->
                if (event is RealtimeEvent.PostThread && event.postId == postId) onPostFrame(event)
            }
        }
        viewModelScope.launch {
            realtime.reactions.collect { update ->
                if (update.targetType != ReactionTarget.MESSAGE) return@collect
                state = state.copy(
                    replies = state.replies.map {
                        if (it.id == update.targetId) {
                            it.copy(reactions = applyReactionFrame(it.reactions, update, selfId))
                        } else {
                            it
                        }
                    },
                )
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { posts.replies(postId) }
                .onSuccess { page ->
                    state = state.copy(replies = page.items, cursor = page.nextCursor, loading = false)
                }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun loadMore() {
        val cursor = state.cursor ?: return
        if (state.loadingMore) return
        viewModelScope.launch {
            state = state.copy(loadingMore = true)
            runCatching { posts.replies(postId, cursor) }
                .onSuccess { page ->
                    val known = state.replies.map { it.id }.toSet()
                    state = state.copy(
                        replies = state.replies + page.items.filterNot { it.id in known },
                        cursor = page.nextCursor,
                        loadingMore = false,
                    )
                }
                .onFailure { state = state.copy(loadingMore = false) }
        }
    }

    fun onDraftChange(value: String) {
        state = state.copy(draft = value, sendError = null)
    }

    /** Reply to a particular message, edit one of yours, or back to a fresh
     *  reply. Editing loads the message's words into the box. */
    fun setMode(mode: ComposerMode) {
        state = when (mode) {
            // Seeded with the delimiters and the message's own mentions, as a
            // channel's edit is, so saving gives back what was there.
            is ComposerMode.Edit -> state.copy(
                mode = mode,
                draft = htmlToPlainText(withMarkDelimiters(mode.message.bodyHtml)),
                mentions = mentionsIn(mode.message.bodyJson),
            )
            // Cancelling an edit drops its text; cancelling a reply keeps the draft.
            ComposerMode.Fresh -> state.copy(
                mode = mode,
                draft = if (state.mode is ComposerMode.Edit) "" else state.draft,
            )
            is ComposerMode.Reply -> state.copy(mode = mode)
        }
    }

    /** People to offer for the `@…` being typed, or none when [query] is null.
     *  The in-flight search is cancelled, so a slow answer for a shorter query
     *  can't land after the one for what is typed now. */
    fun searchMentions(query: String?) {
        searchJob?.cancel()
        if (query == null) {
            state = state.copy(mentionResults = emptyList())
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val found = runCatching { mentionSearch.search(query) }.getOrDefault(emptyList())
            state = state.copy(mentionResults = found)
        }
    }

    fun rememberMention(item: MentionItem) {
        state = state.copy(
            mentions = state.mentions.filterNot { it.label == item.label } + item,
            mentionResults = emptyList(),
        )
    }

    /** Send the reply, or save the edit, in [roomId]: the room the post was
     *  promoted from. Only the people the text still names are mentioned, and
     *  being mentioned is the only way a reply on a post notifies anyone. */
    fun send(roomId: String) {
        val text = state.draft.trim()
        if (text.isEmpty() || state.sending) return
        val named = state.mentions.filter { mentionRuns(text, listOf(it)).isNotEmpty() }
        val mode = state.mode
        state = state.copy(sending = true, sendError = null)
        viewModelScope.launch {
            runCatching {
                when (mode) {
                    is ComposerMode.Edit -> chat.edit(mode.message, text, named)
                    else -> chat.send(
                        roomId,
                        text,
                        replyToId = (mode as? ComposerMode.Reply)?.message?.id,
                        mentions = named,
                        threadPostId = postId,
                    )
                }
            }
                .onSuccess { sent ->
                    state = state.copy(
                        replies = upsert(state.replies, sent),
                        draft = "",
                        mode = ComposerMode.Fresh,
                        mentions = emptyList(),
                        sending = false,
                    )
                }
                .onFailure { state = state.copy(sending = false, sendError = SEND_ERROR) }
        }
    }

    fun delete(message: ChatMessage) {
        viewModelScope.launch {
            runCatching { chat.delete(message.id) }
                .onSuccess { state = state.copy(replies = state.replies.filterNot { it.id == message.id }) }
        }
    }

    /** Optimistic, then reconciled against the server's answer, as in a channel. */
    fun react(message: ChatMessage, emoji: String) {
        val optimistic = message.copy(reactions = toggleReactionLocally(message.reactions, emoji))
        state = state.copy(replies = upsert(state.replies, optimistic))
        viewModelScope.launch {
            val result = runCatching { reactions.toggle(ReactionTarget.MESSAGE, message.id, emoji) }
            val settled = result.getOrNull()?.reactions ?: message.reactions
            state = state.copy(
                replies = state.replies.map { if (it.id == message.id) it.copy(reactions = settled) else it },
            )
        }
    }

    private fun onPostFrame(event: RealtimeEvent.PostThread) {
        state = when (event) {
            is RealtimeEvent.PostReply -> state.copy(
                replies = upsert(state.replies, event.message.maskedFor(blocks)),
                replyCount = event.replyCount ?: state.replyCount,
            )
            is RealtimeEvent.PostReplyDeleted -> state.copy(
                replies = state.replies.filterNot { it.id == event.messageId },
                replyCount = event.replyCount,
            )
            is RealtimeEvent.MessagesPromoted -> state
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load the replies. Try again."
        const val SEND_ERROR = "Couldn't send that. Try again."
        const val SEARCH_DEBOUNCE_MS = 180L
    }
}

/** In place by id, else at the end: replies are oldest first, so a new one is
 *  the newest. A send's answer and its realtime frame both land here, so
 *  whichever arrives second only repaints. */
internal fun upsert(replies: List<ChatMessage>, message: ChatMessage): List<ChatMessage> =
    if (replies.any { it.id == message.id }) {
        replies.map { if (it.id == message.id) message else it }
    } else {
        replies + message
    }
