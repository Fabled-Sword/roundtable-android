package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.PromotedIn

/**
 * Pure transforms over a room's newest-first message list. Kept out of the
 * ViewModel so the list logic is unit-testable and the VM stays lean.
 */

/** Replace [message] by id if present, otherwise prepend it as the newest. Used for
 *  sends and inbound new messages (the optimistic/own copy dedupes by id). */
fun upsertMessage(messages: List<ChatMessage>, message: ChatMessage): List<ChatMessage> {
    val index = messages.indexOfFirst { it.id == message.id }
    return if (index >= 0) {
        messages.toMutableList().also { it[index] = message }
    } else {
        listOf(message) + messages
    }
}

/** Replace [message] by id only if it's already loaded; never inserts. Used for
 *  edits, pins, and reaction updates, where a not-loaded message must not jump in. */
fun replaceMessage(messages: List<ChatMessage>, message: ChatMessage): List<ChatMessage> =
    messages.map { if (it.id == message.id) message else it }

/** Flip the message with [messageId] to its removed (soft-deleted, unpinned) state. */
fun markMessageRemoved(messages: List<ChatMessage>, messageId: String): List<ChatMessage> =
    messages.map { if (it.id == messageId) it.copy(removed = true, pinned = false) else it }

/** Set the pinned flag on the message with [messageId] (for the unpinned event, which
 *  carries only the id). */
fun setMessagePinned(messages: List<ChatMessage>, messageId: String, pinned: Boolean): List<ChatMessage> =
    messages.map { if (it.id == messageId) it.copy(pinned = pinned) else it }

/** Fold a post's frame into a channel: messages that just became a post gain
 *  its chip, and a reply's count moves the chip on every message the post holds.
 *  The replies themselves never enter the channel, and an edit carries no count. */
fun applyPostThread(messages: List<ChatMessage>, event: RealtimeEvent.PostThread): List<ChatMessage> =
    when (event) {
        is RealtimeEvent.MessagesPromoted ->
            if (event.live) markPromoted(messages, event) else unmarkPromoted(messages, event.postId)
        is RealtimeEvent.PostReply -> event.replyCount?.let { setPostReplies(messages, event.postId, it) } ?: messages
        is RealtimeEvent.PostReplyDeleted -> setPostReplies(messages, event.postId, event.replyCount)
    }

private fun markPromoted(messages: List<ChatMessage>, event: RealtimeEvent.MessagesPromoted): List<ChatMessage> {
    val ids = event.messageIds.toSet()
    return messages.map { m ->
        if (m.id in ids && m.promotedIn.none { it.postId == event.postId }) {
            m.copy(promotedIn = m.promotedIn + PromotedIn(event.postId, event.replyCount))
        } else {
            m
        }
    }
}

/** The post was taken down: its messages stop linking to it. */
private fun unmarkPromoted(messages: List<ChatMessage>, postId: String): List<ChatMessage> =
    messages.map { m ->
        if (m.promotedIn.any { it.postId == postId }) {
            m.copy(promotedIn = m.promotedIn.filterNot { it.postId == postId })
        } else {
            m
        }
    }

private fun setPostReplies(messages: List<ChatMessage>, postId: String, count: Int): List<ChatMessage> =
    messages.map { m ->
        if (m.promotedIn.any { it.postId == postId }) {
            m.copy(promotedIn = m.promotedIn.map { if (it.postId == postId) it.copy(replyCount = count) else it })
        } else {
            m
        }
    }
