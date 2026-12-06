package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The rule behind both the "Seen" anchor and what ↑ rewrites. */
class OwnMessagesTest {

    private fun msg(id: String, authorId: String?, removed: Boolean = false) =
        ChatMessage(
            id = id,
            roomId = "r",
            createdAt = "2026-01-01T00:00:00Z",
            author = authorId?.let { Author(id = it, displayName = it) },
            removed = removed,
        )

    // Newest-first, so the first match wins.
    private val room = listOf(
        msg("m4", "other"),
        msg("m3", "me", removed = true),
        msg("m2", "me"),
        msg("m1", "other"),
    )

    @Test
    fun `the last own message skips other people and tombstones`() {
        assertEquals("m2", lastOwnMessageId(room, "me"))
        assertEquals("m2", lastEditableOwn(room, "me")?.id)
    }

    @Test
    fun `a message this device has not sent yet is not one the server can edit`() {
        val queued = listOf(msg("client-abc", "me")) + room
        assertEquals("m2", lastEditableOwn(queued, "me", unsent = setOf("client-abc"))?.id)
    }

    @Test
    fun `every own message still in flight leaves nothing to rewrite`() {
        val queued = listOf(msg("client-abc", "me"), msg("m4", "other"))
        assertNull(lastEditableOwn(queued, "me", unsent = setOf("client-abc")))
    }

    @Test
    fun `a room where the viewer has said nothing has no answer`() {
        assertNull(lastEditableOwn(listOf(msg("m1", "other")), "me"))
        assertNull(lastEditableOwn(emptyList(), "me"))
    }

    // Otherwise a signed-out reader matches the null author of a system message
    // and is handed somebody else's words to edit.
    @Test
    fun `no viewer means no last message`() {
        assertNull(lastEditableOwn(listOf(msg("m1", null)), null))
    }
}
