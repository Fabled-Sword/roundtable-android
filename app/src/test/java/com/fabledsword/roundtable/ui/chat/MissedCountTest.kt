package com.fabledsword.roundtable.ui.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** What "3 new messages" counts, and what it refuses to count. */
class MissedCountTest {

    // Newest-first, as a room's transcript is held.
    private fun room(vararg ids: String) =
        ids.map { ChatMessage(id = it, roomId = "r", createdAt = "2026-01-01T00:00:00Z") }

    @Test
    fun `counts what landed on top of the anchor`() {
        assertEquals(2, countNewerThan(room("new2", "new1", "anchor", "old"), "anchor"))
    }

    @Test
    fun `the newest message is nothing missed`() {
        assertEquals(0, countNewerThan(room("anchor", "old"), "anchor"))
    }

    // The case a remembered list SIZE gets wrong: loading history grows this list
    // at the far end, and none of it is news.
    @Test
    fun `history loaded behind the anchor is not news`() {
        assertEquals(1, countNewerThan(room("new1", "anchor", "old1", "old2", "old3"), "anchor"))
    }

    @Test
    fun `no anchor counts nothing`() {
        assertEquals(0, countNewerThan(room("a", "b"), null))
    }

    @Test
    fun `an anchor that has fallen out of the window counts nothing, not everything`() {
        assertEquals(0, countNewerThan(room("a", "b"), "gone"))
    }
}
