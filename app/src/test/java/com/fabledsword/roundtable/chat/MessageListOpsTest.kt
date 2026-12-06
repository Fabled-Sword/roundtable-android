package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessageListOpsTest {
    private fun msg(id: String, pinned: Boolean = false, removed: Boolean = false) =
        ChatMessage(id = id, roomId = "r", bodyHtml = "<p>$id</p>", pinned = pinned, removed = removed)

    @Test
    fun `upsert replaces an existing message by id, else prepends as newest`() {
        val list = listOf(msg("m2"), msg("m1"))
        // Replace in place.
        val replaced = upsertMessage(list, msg("m1").copy(bodyHtml = "<p>edited</p>"))
        assertEquals(2, replaced.size)
        assertEquals("<p>edited</p>", replaced.last().bodyHtml)
        // Prepend a genuinely new message.
        val added = upsertMessage(list, msg("m3"))
        assertEquals(listOf("m3", "m2", "m1"), added.map { it.id })
    }

    @Test
    fun `replace updates a loaded message but never inserts a missing one`() {
        val list = listOf(msg("m2"), msg("m1"))
        assertEquals("<p>x</p>", replaceMessage(list, msg("m1").copy(bodyHtml = "<p>x</p>")).last().bodyHtml)
        assertEquals(list, replaceMessage(list, msg("gone")))
    }

    @Test
    fun `markMessageRemoved flips removed and clears the pin`() {
        val result = markMessageRemoved(listOf(msg("m1", pinned = true)), "m1").first()
        assertTrue(result.removed)
        assertFalse(result.pinned)
    }

    @Test
    fun `setMessagePinned toggles only the targeted message`() {
        val list = listOf(msg("m1", pinned = true), msg("m2"))
        val unpinned = setMessagePinned(list, "m1", false)
        assertFalse(unpinned.first { it.id == "m1" }.pinned)
        assertFalse(unpinned.first { it.id == "m2" }.pinned)
    }
}
