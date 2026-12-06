package com.fabledsword.roundtable.chat

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The autoplay window, which the web answers identically in
 * frontend/src/utils/autoplayWindow.ts. If one of these changes, that suite
 * changes with it.
 *
 * Case for case with the web suite, with one translation applied throughout:
 * that list is oldest-first so its newest message is at `total - 1`; this one is
 * newest-first so its newest message is at 0. The RULE is the same ten messages
 * either way, which is the whole point of pinning both.
 */
class AutoplayWindowTest {

    /** The positions that autoplay, for a transcript of [total] messages. */
    private fun playing(total: Int, reducedMotion: Boolean = false): List<Int> =
        (0 until total).filter { autoplays(it, reducedMotion) }

    @Test
    fun `plays the newest ten and nothing older`() {
        assertEquals((0..9).toList(), playing(30))
    }

    @Test
    fun `plays everything when the transcript is shorter than the window`() {
        assertEquals(listOf(0, 1, 2, 3), playing(4))
    }

    @Test
    fun `plays nothing in an empty transcript`() {
        assertEquals(emptyList<Int>(), playing(0))
    }

    // The boundary the whole rule turns on, pinned from both sides so an
    // off-by-one cannot pass.
    @Test
    fun `plays all ten at exactly the window`() {
        assertEquals(AUTOPLAY_WINDOW, playing(AUTOPLAY_WINDOW).size)
    }

    @Test
    fun `drops the oldest the moment the transcript passes the window`() {
        val at11 = playing(AUTOPLAY_WINDOW + 1)
        assertEquals(AUTOPLAY_WINDOW, at11.size)
        // Newest-first: the one that stops is the LAST position, not the first.
        assertFalse(AUTOPLAY_WINDOW in at11)
        assertTrue(0 in at11)
    }

    @Test
    fun `counts from the newest end, not the oldest`() {
        // The distinguishing case, and the one that differs in FORM from the web
        // twin while agreeing in substance: there the newest of fifty is index
        // 49, here it is index 0. Both play; both leave the fiftieth alone.
        assertTrue(autoplays(0))
        assertFalse(autoplays(49))
    }

    @Test
    fun `reduced motion stops everything, including the newest message`() {
        assertEquals(emptyList<Int>(), playing(30, reducedMotion = true))
        assertFalse(autoplays(0, reducedMotion = true))
    }

    @Test
    fun `reduced motion stops a transcript shorter than the window too`() {
        // The case a "shrink the window" implementation would get wrong: with
        // three messages there is no window left to shrink, so only an explicit
        // off switch answers false here.
        assertEquals(emptyList<Int>(), playing(3, reducedMotion = true))
    }

    @Test
    fun `a position that does not describe the transcript answers false`() {
        assertFalse(autoplays(-1))
        assertFalse(autoplays(Int.MIN_VALUE))
    }
}
