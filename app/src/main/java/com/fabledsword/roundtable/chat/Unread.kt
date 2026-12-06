package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import kotlinx.datetime.Instant

/**
 * Where reading stopped, so the transcript can draw the line across it.
 *
 * The boundary is `lastReadAt` from the ROOM LIST, captured before the room is
 * marked read — opening a room advances it, so asking afterwards returns "just
 * now", the one answer that cannot draw a line.
 *
 * [newestFirst] is the transcript in the order the app holds it (and renders it,
 * reversed). The line belongs above the OLDEST message the member hasn't seen,
 * which in this order is the last one that qualifies.
 *
 * Their own messages never count: sending marks a room read server-side, so a
 * boundary should never sit behind one, but a stale boundary plus this rule
 * beats "New" pointing at something they wrote themselves. A room with no
 * boundary at all — never opened — gets no line rather than one above the whole
 * page: nothing was left off.
 */
fun firstUnreadId(
    newestFirst: List<ChatMessage>,
    boundary: String?,
    selfId: String?,
): String? {
    val since = boundary?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    return newestFirst
        .lastOrNull { m ->
            m.author?.id != selfId &&
                runCatching { Instant.parse(m.createdAt) }.getOrNull()?.let { it > since } == true
        }
        ?.id
}
