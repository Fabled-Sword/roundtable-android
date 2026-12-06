package com.fabledsword.roundtable.ui.chat

import android.net.Uri
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.MentionsRepository
import com.fabledsword.roundtable.chat.lastEditableOwn
import com.fabledsword.roundtable.chat.mentionRuns
import com.fabledsword.roundtable.chat.replaceMessage
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.MentionItem
import com.fabledsword.roundtable.store.MessageStore
import com.fabledsword.roundtable.store.Outbox
import com.fabledsword.roundtable.store.PendingUploads
import com.fabledsword.roundtable.store.pendingMessage
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.mentionsIn
import com.fabledsword.roundtable.util.withMarkDelimiters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Everything the composer does to a room: the draft, reply/edit mode, sending a
 * message, sending a picture, sending a file.
 *
 * Split out of [ChatRoomViewModel] the way FeedPostActions is split out of
 * FeedViewModel, and for the same two reasons. Reading a room and writing to it
 * are different jobs — one answers the socket and the network, the other answers
 * a finger on the keyboard — and the view model had reached detekt's eleven
 * functions, so the next thing anyone added to it would have failed the build
 * rather than fitted anywhere.
 *
 * It shares the view model's [MutableState] rather than a copy of the state, so
 * `state = state.copy(…)` here and there are the same write to the same object.
 * Handing over a snapshot would have made the composer's optimistic insert race
 * every frame that arrives while someone is typing.
 */
internal class RoomComposerActions(
    private val scope: CoroutineScope,
    stateHolder: MutableState<ChatRoomUiState>,
    private val roomId: String,
    private val repository: ChatRepository,
    private val store: MessageStore,
    private val outbox: Outbox,
    private val uploads: PendingUploads,
    private val mentions: MentionsRepository,
    private val auth: AuthController,
    // The view model owns the typing throttle (it holds RoomPresence) and the
    // presence labels, so those stay there and arrive as hooks.
    private val onTyping: () -> Unit,
    private val onChanged: () -> Unit,
) {
    private var state by stateHolder

    fun onDraftChange(value: String) {
        val startedTyping = value.isNotBlank() && value != state.draft
        state = state.copy(draft = value, sendError = null)
        if (startedTyping) onTyping()
    }

    /** Enter reply/edit mode or clear back to a fresh composer. */
    fun setComposer(mode: ComposerMode) {
        state = when (mode) {
            // Cancelling an edit discards its preloaded text; cancelling a reply keeps
            // whatever the user was already composing.
            ComposerMode.Fresh -> state.copy(
                replyingTo = null,
                editing = null,
                draft = if (state.editing != null) "" else state.draft,
            )
            is ComposerMode.Reply -> state.copy(replyingTo = mode.message, editing = null)
            // Seeded WITH the delimiters, so what comes back is what was
            // typed: flattening the HTML on its own drops every mark, and the
            // save would then send the message back stripped of them.
            is ComposerMode.Edit -> state.copy(
                editing = mode.message,
                replyingTo = null,
                draft = htmlToPlainText(withMarkDelimiters(mode.message.bodyHtml)),
                // Seeded from the message itself. The mention set is otherwise
                // whatever was picked THIS session — nothing — and a mention is
                // matched by its label, so `@Ana` would survive the round trip
                // as plain text and quietly lose its link.
                mentions = mentionsIn(mode.message.bodyJson),
            )
        }
    }

    /**
     * Rewrite the last thing you said here — what ↑ reaches for.
     *
     * Only a hardware keyboard can press it, so this is the tablet and desk-dock
     * half of a shortcut the web client has properly; the sheet's own Edit is
     * what a thumb uses. Silence when there is nothing of yours to rewrite: the
     * key was pressed in an empty box, and an error for a key somebody may not
     * have meant to press is worse than nothing happening.
     */
    fun editLastOwn() {
        val target = lastEditableOwn(
            state.messages,
            auth.currentUser()?.id,
            unsent = state.pending + state.failed,
        ) ?: return
        setComposer(ComposerMode.Edit(target))
    }

    /**
     * Offer what `@…` might mean, or clear the offer when [query] is null.
     *
     * Debounced, and the in-flight search is CANCELLED rather than allowed to
     * finish — otherwise a slow answer for `@a` lands after the fast one for
     * `@ana` and the list flips back to a stale set under the finger about to
     * tap it.
     */
    fun searchMentions(query: String?) {
        searchJob?.cancel()
        if (query == null) {
            if (state.mentionResults.isNotEmpty()) state = state.copy(mentionResults = emptyList())
            return
        }
        searchJob = scope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            val found = runCatching { mentions.search(query) }.getOrDefault(emptyList())
            state = state.copy(mentionResults = found)
        }
    }

    /**
     * Remember that [item] was chosen, so the send can turn it into a mention.
     *
     * The composer keeps WHO was picked, not where in the string they landed —
     * an offset stops being true the moment anyone edits earlier in the line.
     * The doc builder re-finds them by label (chat/MentionText.kt).
     */
    fun rememberMention(item: MentionItem) {
        val kept = state.mentions.filterNot { it.label == item.label } + item
        state = state.copy(mentions = kept, mentionResults = emptyList())
    }

    /**
     * Hand a message to the outbox and clear the composer.
     *
     * **The draft clears immediately, because the message is already safe.** It
     * is written to disk before anything is attempted, so it survives a lost
     * signal, a force-quit, or a reboot — the outbox hands it over when it can.
     * Waiting for the server before clearing is what made "Couldn't send. Try
     * again." the member's problem instead of the app's.
     *
     * Editing is unchanged: it targets a message the server already has, so
     * there is nothing to queue and no id to mint.
     */
    fun send() {
        val text = state.draft.trim()
        val editing = state.editing
        // A held attachment IS something to send, with or without words, so it
        // is asked about BEFORE the empty-draft check — which would otherwise
        // swallow a wordless picture, the commonest thing anyone sends.
        val attachment = state.attachment
        when {
            editing != null -> if (text.isNotEmpty()) saveEdit(editing, text)
            attachment != null -> queue(attachment)
            text.isNotEmpty() -> queueText(text)
        }
    }

    private fun queueText(text: String) {
        val replyId = state.replyingTo?.id
        val local = pendingMessage(text, replyId, auth.currentUser())
        // Only the ones this text actually still names. Someone picked and then
        // deleted shouldn't be pinged by a message that no longer mentions them.
        val named = state.mentions.filter { item -> mentionRuns(text, listOf(item)).isNotEmpty() }
        state = state.copy(
            draft = "",
            sendError = null,
            replyingTo = null,
            messages = listOf(local) + state.messages,
            pending = state.pending + local.id,
            mentions = emptyList(),
            mentionResults = emptyList(),
        )
        scope.launch {
            runCatching {
                store.putPending(
                    roomId, local, text, replyId,
                    mentionsJson = named.takeIf { it.isNotEmpty() }
                        ?.let { Json.encodeToString(ListSerializer(MentionItem.serializer()), it) },
                )
            }
            outbox.kick()
        }
        onChanged()
    }

    private fun saveEdit(original: ChatMessage, text: String) {
        // Only the ones the new text still names — the same rule a send uses.
        // Someone taken out of an edited message should not stay mentioned in it.
        val named = state.mentions.filter { item -> mentionRuns(text, listOf(item)).isNotEmpty() }
        state = state.copy(sending = true, sendError = null)
        scope.launch {
            runCatching { repository.edit(original, text, named) }
                .onSuccess { message ->
                    state = state.copy(
                        draft = "", sending = false, editing = null, replyingTo = null,
                        messages = replaceMessage(state.messages, message),
                    )
                }
                .onFailure { state = state.copy(sending = false, sendError = SEND_ERROR) }
        }
    }

    /**
     * Hold a picked picture in the draft. It does NOT send.
     *
     * Does not send: the + button sits beside the text field under a thumb, and
     * a stray tap would post a file to a room with no confirmation and no undo.
     * The draft still becomes the caption, and can be written afterwards too.
     *
     * One function for both kinds rather than two named ones, because this class
     * sits one under detekt's function ceiling and the split bought nothing the
     * parameter doesn't say.
     */
    fun attach(uri: Uri, asFile: Boolean) {
        if (!asFile) {
            state = state.copy(attachment = DraftAttachment(uri.toString(), name = null), sendError = null)
            return
        }
        scope.launch {
            // A file's name is read NOW, while the picker's URI is still ours to
            // ask. It is also what the server checks the extension against, so a
            // file we cannot name is one we cannot send — better said at the pick
            // than after a wait at the send. A picture needs none of this: it
            // shows itself, and the server reads its type from the bytes.
            val fileName = uploads.displayName(uri)
            state = if (fileName == null) {
                state.copy(sendError = FILE_NAME_ERROR)
            } else {
                state.copy(attachment = DraftAttachment(uri.toString(), fileName), sendError = null)
            }
        }
    }

    /** Take it back off the draft. The whole point of holding it. */
    fun clearAttachment() {
        state = state.copy(attachment = null, sendError = null)
    }

    private fun queue(attachment: DraftAttachment) {
        val uri = Uri.parse(attachment.uri)
        val caption = state.draft.trim()
        val replyId = state.replyingTo?.id
        val local = pendingMessage(caption, replyId, auth.currentUser())
        val fileName = attachment.name
        scope.launch {
            // Our own copy next, and only then a promise. The picker's URI is
            // granted to this process, not to the app — queueing it would mean
            // an attachment that sends while the app is alive and never after a
            // restart, which is the case the outbox exists for.
            val kept = uploads.keep(local.id, uri)
            if (kept == null) {
                state = state.copy(sendError = if (attachment.isFile) FILE_ERROR else IMAGE_ERROR)
                return@launch
            }
            state = state.copy(
                draft = "",
                sendError = null,
                replyingTo = null,
                attachment = null,
                messages = listOf(local) + state.messages,
                pending = state.pending + local.id,
                // A picture shows itself while it waits; a file has nothing to
                // show but its name, so the two are tracked apart.
                pendingImages = if (fileName == null) {
                    state.pendingImages + (local.id to kept.toString())
                } else {
                    state.pendingImages
                },
                pendingFiles = fileName?.let { state.pendingFiles + (local.id to it) }
                    ?: state.pendingFiles,
            )
            runCatching {
                store.putPending(roomId, local, caption, replyId, kept.toString(), fileName)
            }
            outbox.kick()
            onChanged()
        }
    }

    private var searchJob: Job? = null

    private companion object {
        // Long enough to coalesce typing, short enough that the list feels
        // attached to the keyboard rather than trailing it.
        const val SEARCH_DEBOUNCE_MS = 180L
        const val SEND_ERROR = "Couldn't send. Try again."
        // Only reachable when the picked file can't be read at all — the
        // sending itself is the outbox's problem now, and it doesn't give up.
        const val IMAGE_ERROR = "Couldn't read that image. Try another."
        const val FILE_ERROR = "Couldn't read that file. Try another."
        // A picker is not obliged to name what it hands over, and the name is
        // what the server checks the file against.
        const val FILE_NAME_ERROR = "Couldn't tell what that file is called. Try another."
    }
}
