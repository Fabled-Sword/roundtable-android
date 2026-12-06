package com.fabledsword.roundtable.store

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.SelfUser
import java.time.Instant
import java.util.UUID

/**
 * A message the server has never seen, shaped like one it has.
 *
 * The transcript renders `ChatMessage` and nothing else, so a queued message has
 * to be one — otherwise every row in the list needs to know about two kinds of
 * message, which is how a "pending" branch ends up missing from the reply
 * handler, the reaction handler, and so on.
 *
 * Its [ChatMessage.id] is the client id. That is deliberate: it makes the local
 * copy addressable by the same key the server will echo back, so [reconcile] can
 * find and replace it without a second lookup table.
 */
fun pendingMessage(text: String, replyToId: String?, self: SelfUser?): ChatMessage {
    val clientId = UUID.randomUUID().toString()
    return ChatMessage(
        id = clientId,
        clientId = clientId,
        // Local time, and only ever a placeholder: the server assigns the real
        // one when the message lands, which is what decides where it finally
        // sits. Until then the transcript keeps unsent messages at the bottom
        // regardless of this value.
        createdAt = Instant.now().toString(),
        author = self?.let {
            Author(id = it.id, displayName = it.displayName, handle = it.handle, avatarPath = it.avatarPath)
        },
        // Escaped, not rendered. The server owns rendering — links, mentions and
        // emoji all resolve there — and guessing at it here would mean the
        // message visibly changes when it lands.
        bodyHtml = escapeHtml(text),
        replyTo = replyToId?.let { com.fabledsword.roundtable.models.wire.ReplyStub(id = it) },
    )
}

/**
 * Swap a local copy for the server's.
 *
 * Removes anything keyed by the arriving message's client id, then upserts —
 * which is what makes a message appear exactly once no matter which path
 * confirms it first, the send response or the realtime socket.
 *
 * Position comes from the incoming message, not the one being replaced. A
 * message queued at 09:00 and sent at 11:00 belongs after everything that
 * happened in between, and that is where the server's timestamp puts it.
 */
fun reconcile(messages: List<ChatMessage>, incoming: ChatMessage): List<ChatMessage> {
    val withoutLocal = messages.filterNot { it.id == incoming.clientId }
    val index = withoutLocal.indexOfFirst { it.id == incoming.id }
    return if (index >= 0) {
        withoutLocal.toMutableList().also { it[index] = incoming }
    } else {
        // Newest-first list, so the head is the newest — which a message that
        // has only just landed is.
        listOf(incoming) + withoutLocal
    }
}

/** The five characters that would otherwise turn a typed message into markup.
 *
 *  Only used for the brief window before the server's rendering arrives, but a
 *  message containing `<b>` must not render bold for that window and then stop. */
private fun escapeHtml(text: String): String = buildString(text.length) {
    text.forEach { char ->
        when (char) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(char)
        }
    }
}
