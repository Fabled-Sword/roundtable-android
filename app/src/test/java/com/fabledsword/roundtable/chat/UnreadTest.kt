package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Where the "New" line goes.
 *
 * The list here is newest-first, the order the app holds and renders (reversed).
 * The line belongs above the OLDEST thing they haven't seen, so the answer is
 * the LAST qualifying entry — get that backwards and the line lands on the most
 * recent message, marking everything above it as read.
 */
class UnreadTest {

    private val me = "me"
    private val them = "them"

    private fun msg(id: String, at: String, author: String = them) =
        ChatMessage(id = id, roomId = "r1", createdAt = at, author = Author(id = author))

    // Newest first, as the transcript is held.
    private val timeline = listOf(
        msg("c", "2026-08-16T12:00:00Z"),
        msg("b", "2026-08-16T11:00:00Z"),
        msg("a", "2026-08-16T10:00:00Z"),
    )

    @Test
    fun `the line goes above the oldest message they have not seen`() {
        assertEquals("b", firstUnreadId(timeline, "2026-08-16T10:30:00Z", me))
    }

    @Test
    fun `nothing to draw when the whole page is older than the boundary`() {
        assertNull(firstUnreadId(timeline, "2026-08-16T23:00:00Z", me))
    }

    @Test
    fun `the whole page is new`() {
        assertEquals("a", firstUnreadId(timeline, "2026-08-16T09:00:00Z", me))
    }

    @Test
    fun `a message exactly on the boundary counts as read`() {
        // The server writes last_read_at from the message it just delivered, so
        // an equal timestamp WAS read. Strictly-newer, or the line lands one
        // message early every single time.
        assertEquals("c", firstUnreadId(timeline, "2026-08-16T11:00:00Z", me))
    }

    @Test
    fun `never points at something you wrote yourself`() {
        val mine = listOf(
            msg("c", "2026-08-16T12:00:00Z"),
            msg("mine", "2026-08-16T11:00:00Z", author = me),
            msg("a", "2026-08-16T10:00:00Z"),
        )
        assertEquals("c", firstUnreadId(mine, "2026-08-16T10:30:00Z", me))
    }

    @Test
    fun `a room never opened gets no line`() {
        // Not the top of the page: nothing was left off, and opening at the
        // start of a long history is not "where you left off".
        assertNull(firstUnreadId(timeline, null, me))
        assertNull(firstUnreadId(timeline, "", me))
    }

    @Test
    fun `an unparseable boundary draws nothing rather than guessing`() {
        assertNull(firstUnreadId(timeline, "not a date", me))
    }

    @Test
    fun `an empty room draws nothing`() {
        assertNull(firstUnreadId(emptyList(), "2026-08-16T10:00:00Z", me))
    }
}
