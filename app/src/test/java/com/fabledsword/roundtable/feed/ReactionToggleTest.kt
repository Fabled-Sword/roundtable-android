package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.ReactionSummary
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class ReactionToggleTest {
    @Test
    fun `reacting with a new emoji appends it as yours`() {
        val result = toggleReactionLocally(emptyList(), "👍")
        assertEquals(listOf(ReactionSummary("👍", 1, you = true)), result)
    }

    @Test
    fun `reacting with an existing emoji you have not used increments and marks you`() {
        val start = listOf(ReactionSummary("🔥", 2, you = false))
        assertEquals(listOf(ReactionSummary("🔥", 3, you = true)), toggleReactionLocally(start, "🔥"))
    }

    @Test
    fun `un-reacting decrements and clears you when others remain`() {
        val start = listOf(ReactionSummary("🎉", 3, you = true))
        assertEquals(listOf(ReactionSummary("🎉", 2, you = false)), toggleReactionLocally(start, "🎉"))
    }

    @Test
    fun `un-reacting the last one drops the entry`() {
        val start = listOf(ReactionSummary("😢", 1, you = true))
        assertEquals(emptyList(), toggleReactionLocally(start, "😢"))
    }

    @Test
    fun `toggling leaves other emoji untouched`() {
        val start = listOf(ReactionSummary("👍", 5, you = false), ReactionSummary("❤️", 1, you = true))
        val result = toggleReactionLocally(start, "👍")
        assertEquals(listOf(ReactionSummary("👍", 6, you = true), ReactionSummary("❤️", 1, you = true)), result)
    }
}
