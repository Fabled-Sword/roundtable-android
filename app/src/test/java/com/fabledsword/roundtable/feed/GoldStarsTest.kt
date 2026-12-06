package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.GoldStarHand
import com.fabledsword.roundtable.models.wire.ReactionSummary
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.test.assertEquals

class GoldStarsTest {
    private val now = Instant.parse("2026-10-16T12:00:00Z")

    @Test
    fun `the refill rounds up to the unit it is told in`() {
        assertEquals("in 10m", refillIn(Instant.parse("2026-10-16T12:10:00Z"), now))
        assertEquals("in 3h", refillIn(Instant.parse("2026-10-16T14:30:00Z"), now))
        assertEquals("in 3d", refillIn(Instant.parse("2026-10-18T13:00:00Z"), now))
    }

    @Test
    fun `the hand names what is left, or when the next one comes`() {
        val hand = GoldStarHand(enabled = true, perWeek = 3, left = 2)
        assertEquals("2 of 3 gold stars left this week", handLine(hand, now))
        val empty = hand.copy(left = 0, nextRefill = "2026-10-16T13:00:00+00:00")
        assertEquals("No gold stars left — the next one comes back in 1h", handLine(empty, now))
    }

    @Test
    fun `with stars off the star chip is hidden and the rest are kept`() {
        val chips = listOf(ReactionSummary("👍", 2), ReactionSummary(GOLD_STAR, 1))
        assertEquals(listOf(ReactionSummary("👍", 2)), visibleReactions(chips, starsEnabled = false))
        assertEquals(chips, visibleReactions(chips, starsEnabled = true))
    }
}
