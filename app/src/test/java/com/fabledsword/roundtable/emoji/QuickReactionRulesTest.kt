package com.fabledsword.roundtable.emoji

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The rule behind the six faces on the quick row. */
class QuickReactionRulesTest {

    @Test
    fun `an untouched install still offers a full row`() {
        assertEquals(DEFAULT_QUICK, quickReactions(emptyList()))
    }

    @Test
    fun `the row is always exactly six, however little history there is`() {
        assertEquals(QUICK_SLOTS, quickReactions(listOf("🦆")).size)
        assertEquals(QUICK_SLOTS, quickReactions(emptyList()).size)
    }

    @Test
    fun `what you reached for last comes first, and the defaults fill in behind`() {
        val row = quickReactions(listOf("🦆", "🧀"))
        assertEquals(listOf("🦆", "🧀"), row.take(2))
        assertTrue(row.drop(2).all { it in DEFAULT_QUICK })
    }

    // Otherwise a default that is ALSO a favourite would take two slots and
    // squeeze a real one off the end.
    @Test
    fun `a favourite that is also a default appears once`() {
        val row = quickReactions(listOf("🔥"))
        assertEquals(row.size, row.distinct().size)
        assertEquals("🔥", row.first())
    }

    @Test
    fun `custom emoji rank like any other token`() {
        assertEquals(":partyblob:", quickReactions(listOf(":partyblob:")).first())
    }

    @Test
    fun `using one promotes it rather than duplicating it`() {
        assertEquals(listOf("🧀", "🦆"), withUse(listOf("🦆", "🧀"), "🧀"))
    }

    @Test
    fun `a new one goes to the front`() {
        assertEquals(listOf("🐝", "🦆"), withUse(listOf("🦆"), "🐝"))
    }

    // The tail is what the row falls back to, so it is kept well past six —
    // one odd reaction must not permanently evict a habit.
    @Test
    fun `history runs deeper than the row it feeds`() {
        val long = (1..40).map { "e$it" }
        val kept = withUse(long, "new")
        assertTrue(kept.size > QUICK_SLOTS, "kept ${kept.size}")
        assertEquals("new", kept.first())
    }

    @Test
    fun `history is capped rather than growing forever`() {
        var history = emptyList<String>()
        repeat(200) { history = withUse(history, "e$it") }
        assertTrue(history.size <= 24, "grew to ${history.size}")
    }

    @Test
    fun `a blank token is not a reaction and changes nothing`() {
        assertEquals(listOf("🦆"), withUse(listOf("🦆"), ""))
    }
}
