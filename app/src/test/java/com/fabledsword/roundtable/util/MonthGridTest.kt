package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MonthGridTest {
    @Test
    fun `grid is 42 Sunday-started days covering the month`() {
        val days = monthGridDays(YearMonth.of(2026, 7))
        assertEquals(42, days.size)
        assertEquals(DayOfWeek.SUNDAY, days.first().dayOfWeek)
        assertTrue(days.contains(LocalDate.of(2026, 7, 1)))
        assertEquals(days.first().plusDays(41), days.last())
    }

    @Test
    fun `dayKeyOf is the ISO date`() {
        assertEquals("2026-07-05", dayKeyOf(LocalDate.of(2026, 7, 5)))
    }

    @Test
    fun `grid range spans from before to after in order`() {
        val (from, to) = gridRange(YearMonth.of(2026, 7))
        assertTrue(from.isNotBlank() && to.isNotBlank())
        assertTrue(from < to)
    }

    @Test
    fun `a single-day event occupies one day key`() {
        assertEquals(listOf("2026-07-15"), eventDayKeys("2026-07-15T00:00:00Z", null, true))
        assertEquals(1, eventDayKeys("2026-07-15T14:00:00Z", "2026-07-15T15:00:00Z", false).size)
    }

    @Test
    fun `a multi-day all-day event spans every day inclusive`() {
        assertEquals(
            listOf("2026-07-15", "2026-07-16", "2026-07-17"),
            eventDayKeys("2026-07-15T00:00:00Z", "2026-07-17T00:00:00Z", true),
        )
    }
}
