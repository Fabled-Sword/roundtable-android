package com.fabledsword.roundtable.chat

import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

/**
 * The reconnect wait.
 *
 * Worth testing because the cost of getting it wrong is invisible: a retry that
 * is too eager drains a battery overnight against a server that is simply down,
 * and nothing on screen says so.
 */
class BackoffTest {

    private fun bounds(attempt: Int): Pair<Long, Long> {
        val ideal = (RealtimeBackoff.BASE_MS shl attempt.coerceAtMost(RealtimeBackoff.MAX_DOUBLINGS))
            .coerceAtMost(RealtimeBackoff.MAX_MS)
        return (ideal * 0.75).toLong() to (ideal * 1.25).toLong()
    }

    @Test
    fun `the wait grows with each attempt`() {
        // Sampled rather than compared pairwise: jitter means attempt N+1 can
        // legitimately land below attempt N, and asserting otherwise would give
        // a test that fails a few times a year for no reason.
        for (attempt in 0..6) {
            val (low, high) = bounds(attempt)
            repeat(SAMPLES) {
                val wait = backoffMillis(attempt)
                assertTrue(wait in low..high, "attempt $attempt gave ${wait}ms, want $low..$high")
            }
        }
    }

    @Test
    fun `it never waits longer than the cap allows`() {
        val ceiling = (RealtimeBackoff.MAX_MS * 1.25).toLong()
        // Far past the doubling limit: a device that has been failing for days
        // must not shift its way into an absurd delay, or an overflow.
        for (attempt in listOf(8, 20, 100, Int.MAX_VALUE)) {
            repeat(SAMPLES) {
                val wait = backoffMillis(attempt)
                assertTrue(wait in 1..ceiling, "attempt $attempt gave ${wait}ms")
            }
        }
    }

    @Test
    fun `the first wait is about two seconds, not instant`() {
        val (low, high) = bounds(0)
        assertTrue(backoffMillis(0) in low..high)
        assertTrue(low >= 1_000)
    }

    // Two devices dropped by the same server restart must not come back in the
    // same instant. Jitter is the whole reason this isn't a pure function of the
    // attempt number, so a regression that removed it would be silent otherwise.
    @Test
    fun `two devices on the same attempt do not agree`() {
        val waits = (1..SAMPLES).map { backoffMillis(4) }.toSet()
        assertTrue(waits.size > 1, "every sample was identical — jitter is gone")
    }

    private companion object {
        const val SAMPLES = 200
    }
}
