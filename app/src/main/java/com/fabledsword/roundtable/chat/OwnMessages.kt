package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage

// Finding the last thing the viewer said in a room.
//
// Two surfaces ask it: the "Seen" caption hangs off the viewer's newest message,
// and ↑ on a hardware keyboard rewrites it. One walker serves both, because a
// second would eventually disagree — and the disagreement would read as ↑
// editing a message other than the one wearing the receipt. The web client keeps
// the same pair in `utils/ownMessage.ts` for the same reason.
//
// A room's messages are held newest-first here, so the first match is the most
// recent — the opposite of the web transcript, which walks backwards.

/**
 * The viewer's newest message the server actually has, or null.
 *
 * [unsent] holds the ids of messages this device is still carrying — queued or
 * failed. Those ids are CLIENT ids the server has never seen, so an edit
 * addressed to one would be a request about a message that does not exist; the
 * newest one worth offering is the one underneath.
 */
fun lastEditableOwn(
    messages: List<ChatMessage>,
    selfId: String?,
    unsent: Set<String> = emptySet(),
): ChatMessage? {
    if (selfId == null) return null
    return messages.firstOrNull { !it.removed && it.author?.id == selfId && it.id !in unsent }
}

/** The id of the viewer's newest standing message — the "Seen" anchor. */
fun lastOwnMessageId(messages: List<ChatMessage>, selfId: String?): String? =
    lastEditableOwn(messages, selfId)?.id
