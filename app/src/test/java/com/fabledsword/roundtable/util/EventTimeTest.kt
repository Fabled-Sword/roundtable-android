package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import java.time.LocalDate
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EventTimeTest {

    private val today = LocalDate.of(2026, 10, 16)

    @Test
    fun `an agenda day says its year only when it isn't this one`() {
        // A yearly event's next date, most of a year out.
        assertTrue(eventDayLabel("2027-07-04T00:00:00Z", allDay = true, today = today).endsWith("2027"))
        assertFalse(eventDayLabel("2026-11-01T00:00:00Z", allDay = true, today = today).contains("2026"))
    }
}
