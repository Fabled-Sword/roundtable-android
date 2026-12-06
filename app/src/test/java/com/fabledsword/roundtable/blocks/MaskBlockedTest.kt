package com.fabledsword.roundtable.blocks

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ReactionSummary
import com.fabledsword.roundtable.models.wire.ReplyStub
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * This runs on LIVE messages only — a realtime frame is one payload broadcast to
 * the whole room, so it is the one thing the server cannot filter per viewer.
 * Every case here is a field that would otherwise carry the blocked member into
 * a surface the viewer already asked to be rid of them in.
 */
class MaskBlockedTest {
    private fun message() = ChatMessage(
        id = "m1",
        roomId = "r1",
        createdAt = "2026-08-18T00:00:00+00:00",
        author = Author(id = "u2", displayName = "Boris", handle = "boris"),
        bodyHtml = "<p>something</p>",
        reactions = listOf(ReactionSummary(emoji = "👍", count = 2)),
    )

    @Test
    fun `the message stays in the timeline rather than being dropped`() {
        // A gap would leave the replies around it reading as non-sequiturs.
        val masked = maskBlocked(message())
        assertEquals("m1", masked.id)
        assertEquals("r1", masked.roomId)
        assertEquals("2026-08-18T00:00:00+00:00", masked.createdAt)
        assertTrue(masked.blocked)
    }

    @Test
    fun `the words go`() {
        assertEquals("", maskBlocked(message()).bodyHtml)
    }

    @Test
    fun `the name and picture go too`() {
        // "Blocked message" over their face delivers the person several times a
        // screen, which is the thing being avoided.
        assertNull(maskBlocked(message()).author)
    }

    @Test
    fun `their reactions go`() {
        assertEquals(emptyList(), maskBlocked(message()).reactions)
    }

    @Test
    fun `a quoted excerpt goes, or it smuggles other words in`() {
        val quoting = message().copy(
            replyTo = ReplyStub(id = "m0", excerpt = "the words themselves"),
        )
        assertNull(maskBlocked(quoting).replyTo)
    }

    @Test
    fun `it does not hold the room's attention`() {
        val pinned = message().copy(pinned = true, pinPending = true)
        val masked = maskBlocked(pinned)
        assertFalse(masked.pinned)
        assertFalse(masked.pinPending)
    }

    @Test
    fun `it reads as blocked rather than as deleted`() {
        // Two different tombstones: "deleted" says a moderator acted and
        // everyone sees it; this one is personal and only this viewer sees it.
        assertFalse(maskBlocked(message()).removed)
    }

    @Test
    fun `the original is left alone`() {
        val original = message()
        maskBlocked(original)
        assertEquals("<p>something</p>", original.bodyHtml)
        assertEquals("Boris", original.author?.displayName)
    }
}
