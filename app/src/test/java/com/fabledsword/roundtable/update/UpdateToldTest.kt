package com.fabledsword.roundtable.update

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the app asks the server again, and when it mentions a build again. */
class UpdateToldTest {
    private val now = 1_000_000_000L

    @Test
    fun `the server is asked at most once an hour`() {
        assertTrue(dueToAsk(askedAt = 0L, now = now))
        assertFalse(dueToAsk(askedAt = now - ASK_AGAIN_AFTER_MS + 1, now = now))
        assertTrue(dueToAsk(askedAt = now - ASK_AGAIN_AFTER_MS, now = now))
    }

    @Test
    fun `a new build is news at once`() {
        assertTrue(dueToSay("2026.12.05.1500", toldVersion = "2026.12.04.0900", toldAt = now, now = now))
    }

    @Test
    fun `the same build is mentioned again only after a day`() {
        assertFalse(dueToSay("v", toldVersion = "v", toldAt = now - SAY_AGAIN_AFTER_MS + 1, now = now))
        assertTrue(dueToSay("v", toldVersion = "v", toldAt = now - SAY_AGAIN_AFTER_MS, now = now))
    }
}
