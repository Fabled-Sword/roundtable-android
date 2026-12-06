package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RecurrenceTest {
    @Test
    fun `no recurrence string parses to a one-off spec`() {
        val spec = parseRepeat(null)
        assertNull(spec.freq)
        assertEquals(RepeatEnd.NEVER, spec.end)
    }

    @Test
    fun `weekly until rule round-trips freq, interval, and end date`() {
        val spec = parseRepeat("RRULE:FREQ=WEEKLY;INTERVAL=2;UNTIL=20260901T000000Z")
        assertEquals(RepeatFreq.WEEKLY, spec.freq)
        assertEquals(2, spec.interval)
        assertEquals(RepeatEnd.UNTIL, spec.end)
        assertEquals(LocalDate.of(2026, 9, 1), spec.until)
    }

    @Test
    fun `count rule parses the occurrence count`() {
        val spec = parseRepeat("RRULE:FREQ=DAILY;INTERVAL=1;COUNT=5")
        assertEquals(RepeatFreq.DAILY, spec.freq)
        assertEquals(RepeatEnd.COUNT, spec.end)
        assertEquals(5, spec.count)
    }

    @Test
    fun `repeat_freq wire is empty for a one-off and the FREQ name otherwise`() {
        assertEquals("", repeatFreqWire(RepeatSpec()))
        assertEquals("WEEKLY", repeatFreqWire(RepeatSpec(freq = RepeatFreq.WEEKLY)))
    }

    @Test
    fun `interval and count values are only sent when relevant`() {
        assertNull(repeatIntervalValue(RepeatSpec()))
        assertEquals(3, repeatIntervalValue(RepeatSpec(freq = RepeatFreq.DAILY, interval = 3)))
        assertNull(repeatCountValue(RepeatSpec(freq = RepeatFreq.DAILY, end = RepeatEnd.NEVER)))
        assertEquals(4, repeatCountValue(RepeatSpec(freq = RepeatFreq.DAILY, end = RepeatEnd.COUNT, count = 4)))
    }

    @Test
    fun `until ISO is only produced for an until rule with a date`() {
        assertNull(repeatUntilIso(RepeatSpec(freq = RepeatFreq.WEEKLY, end = RepeatEnd.NEVER)))
        assertNull(repeatUntilIso(RepeatSpec(freq = RepeatFreq.WEEKLY, end = RepeatEnd.UNTIL, until = null)))
        val iso = repeatUntilIso(
            RepeatSpec(freq = RepeatFreq.WEEKLY, end = RepeatEnd.UNTIL, until = LocalDate.of(2026, 9, 1)),
        )
        assertNotNull(iso)
    }
}
