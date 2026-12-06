package com.fabledsword.roundtable.blocks

import com.fabledsword.roundtable.models.wire.ChatMessage

/**
 * The tombstone the server would have sent, applied to a message that arrived
 * live.
 *
 * A realtime message is ONE payload broadcast to the whole room, so the server
 * cannot filter it per recipient the way it filters everything it serves over
 * HTTP (chat/serialize.py). This builds the same shape client-side, so a blocked
 * member's live arrival looks exactly like their history does after a relaunch
 * rather than appearing in full until the app is restarted.
 *
 * The body and the author are DROPPED rather than merely hidden by the row that
 * draws them: a message is also read by the room-list preview, by reply
 * excerpts, and by the notification path, and a cover only one composable knows
 * about is a cover the next one forgets.
 */
fun maskBlocked(message: ChatMessage): ChatMessage =
    message.copy(
        author = null,
        bodyHtml = "",
        reactions = emptyList(),
        replyTo = null,
        poll = null,
        pinned = false,
        pinPending = false,
        // Not `removed`: that tombstone means a moderator acted and everyone
        // sees it. This one is personal and only this viewer sees it.
        removed = false,
        removedBy = null,
        blocked = true,
    )

/** [message] as this viewer should see it. */
fun ChatMessage.maskedFor(blocks: BlockRegistry): ChatMessage =
    if (blocks.isBlocked(author?.id)) maskBlocked(this) else this
