package com.fabledsword.roundtable.util

import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The clock, which is testable because `relativeTime` takes the instant rather
 * than reading `Clock.System.now()` inside itself. That also keeps it visible
 * to Compose.
 */
class RelativeTimeTest {
    private val now = Instant.parse("2026-08-23T12:00:00Z")

    private fun ago(text: String) = relativeTime(text, now)

    @Test
    fun `the last minute reads as now`() {
        assertEquals("now", ago("2026-08-23T11:59:30Z"))
    }

    @Test
    fun `minutes, hours, days and weeks each get their own unit`() {
        assertEquals("5m", ago("2026-08-23T11:55:00Z"))
        assertEquals("3h", ago("2026-08-23T09:00:00Z"))
        assertEquals("2d", ago("2026-08-21T12:00:00Z"))
        assertEquals("4w", ago("2026-07-26T12:00:00Z"))
    }

    @Test
    fun `the boundaries land on the larger unit`() {
        // 59 minutes is still minutes; 60 is an hour. The off-by-one here is the
        // kind that shows "60m" to somebody for a whole minute.
        assertEquals("59m", ago("2026-08-23T11:01:00Z"))
        assertEquals("1h", ago("2026-08-23T11:00:00Z"))
        assertEquals("23h", ago("2026-08-22T13:00:00Z"))
        assertEquals("1d", ago("2026-08-22T12:00:00Z"))
    }

    @Test
    fun `the same instant reads differently as the clock moves`() {
        // The actual bug, stated as a test: one timestamp, two readings. Before
        // `now` was a parameter this could not be expressed at all, which is
        // why a row said "5m" for three hours and nothing caught it.
        val said = "2026-08-23T11:55:00Z"
        assertEquals("5m", relativeTime(said, now))
        assertEquals("3h", relativeTime(said, Instant.parse("2026-08-23T14:56:00Z")))
    }

    @Test
    fun `a future instant clamps to now rather than reading backwards`() {
        // Clock skew between server and phone, not a fact about the future.
        // Only for a moment ago: a future instant (a suspension ending next
        // week) is a job for absoluteTime, not "now".
        assertEquals("now", ago("2026-08-23T12:00:30Z"))
        assertEquals("now", ago("2026-08-30T12:00:00Z"))
    }

    @Test
    fun `an unparseable timestamp renders as nothing rather than as a lie`() {
        assertEquals("", ago("not a date"))
        assertEquals("", ago(""))
    }

    @Test
    fun `absoluteTime names a definite day and time`() {
        // Rendered in the device's zone, so the exact string depends on where
        // the test runs — what must hold is that it is specific and not empty.
        val text = absoluteTime("2026-08-25T18:00:00Z")
        assertTrue(text.isNotEmpty())
        assertTrue(text.contains("Aug"))
    }

    @Test
    fun `absoluteTime is empty for an unparseable timestamp`() {
        assertEquals("", absoluteTime("whenever"))
    }
}
