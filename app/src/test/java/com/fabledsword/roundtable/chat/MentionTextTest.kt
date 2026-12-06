package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.MentionItem
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Finding the `@…` somebody is typing, and finding it again when they send.
 *
 * The second half is the load-bearing one: mentions are matched by LABEL at send
 * time rather than tracked by offset while typing, so editing earlier in the
 * line can't silently shift them (see MentionText.kt).
 */
class MentionQueryTest {
    @Test
    fun `the token under the caret is what gets searched`() {
        assertEquals("an", mentionQuery("hey @an", caret = 7))
    }

    @Test
    fun `a bare at is an empty query, not an absent one`() {
        // The dropdown opens on the first typed letter rather than making people
        // guess it exists.
        assertEquals("", mentionQuery("hey @", caret = 5))
    }

    @Test
    fun `a caret outside any token finds nothing`() {
        assertNull(mentionQuery("nothing here", caret = 5))
    }

    @Test
    fun `an email address is not a mention`() {
        assertNull(mentionQuery("write to ana@example", caret = 20))
    }

    @Test
    fun `a display name with a space is still one token`() {
        assertEquals("Ana Ma", mentionQuery("hi @Ana Ma", caret = 10))
    }

    @Test
    fun `two spaces end the token`() {
        // A name has single spaces in it; a double space means the person moved
        // on and the picker should get out of the way.
        assertNull(mentionQuery("hi @Ana  and then", caret = 17))
    }

    @Test
    fun `the caret before the at is not inside it`() {
        assertNull(mentionQuery("hey @ana", caret = 4))
    }
}

class ApplyMentionTest {
    @Test
    fun `picking replaces the typed token and leaves a trailing space`() {
        // The space closes the token — without it the picker would still think
        // the caret is inside a mention it has already resolved.
        val (text, caret) = applyMention("hey @an", caret = 7, label = "Ana")
        assertEquals("hey @Ana ", text)
        assertEquals(9, caret)
    }

    @Test
    fun `picking mid-sentence keeps what follows`() {
        val (text, caret) = applyMention("hey @an, you there?", caret = 7, label = "Ana")
        assertEquals("hey @Ana , you there?", text)
        assertEquals(9, caret)
    }

    @Test
    fun `picking with no token under the caret changes nothing`() {
        val (text, caret) = applyMention("nothing here", caret = 5, label = "Ana")
        assertEquals("nothing here", text)
        assertEquals(5, caret)
    }
}

class MentionRunsTest {
    private val ana = MentionItem(type = "user", id = "u1", label = "Ana")
    private val anaMarie = MentionItem(type = "user", id = "u2", label = "Ana Marie")
    private val mods = MentionItem(type = "role", id = "r1", label = "Moderators")

    @Test
    fun `a chosen mention is found again in the final text`() {
        val runs = mentionRuns("hey @Ana how are you", listOf(ana))
        assertEquals(1, runs.size)
        assertEquals(4, runs[0].start)
        assertEquals(8, runs[0].end)
        assertEquals("u1", runs[0].item.id)
    }

    @Test
    fun `text typed by hand is not a mention`() {
        // The safe direction: a ping nobody chose to send is worse than one that
        // needed a tap.
        assertEquals(emptyList(), mentionRuns("hey @Ana", emptyList()))
    }

    @Test
    fun `the longest matching label wins`() {
        val runs = mentionRuns("@Ana Marie said so", listOf(ana, anaMarie))
        assertEquals("u2", runs.single().item.id)
    }

    @Test
    fun `a label is not matched inside a longer word`() {
        assertEquals(emptyList(), mentionRuns("@Anabelle waved", listOf(ana)))
    }

    @Test
    fun `people and roles are found in one pass`() {
        val runs = mentionRuns("@Moderators — @Ana can help", listOf(ana, mods))
        assertEquals(listOf("r1", "u1"), runs.map { it.item.id })
    }

    @Test
    fun `editing around a mention keeps it`() {
        // The whole reason for matching by label rather than by offset.
        val runs = mentionRuns("well actually hey @Ana", listOf(ana))
        assertEquals("u1", runs.single().item.id)
    }

    @Test
    fun `breaking the label unmakes the mention`() {
        // Which is what deleting half a name is asking for.
        assertEquals(emptyList(), mentionRuns("hey @An", listOf(ana)))
    }

    @Test
    fun `the same person mentioned twice is found twice`() {
        assertEquals(2, mentionRuns("@Ana and @Ana", listOf(ana)).size)
    }
}
