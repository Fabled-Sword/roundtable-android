package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TiersTest {
    @Test
    fun `writes the numerals a ladder actually reaches`() {
        assertEquals("I", tierNumeral(1))
        assertEquals("IV", tierNumeral(4))
        assertEquals("IX", tierNumeral(9))
        assertEquals("XII", tierNumeral(12))
        assertEquals("", tierNumeral(null))
    }

    @Test
    fun `marks a rung of a ladder but not a one-off or a one-rung track`() {
        assertTrue(isTiered(2, 9))
        assertFalse(isTiered(null, null))
        assertFalse(isTiered(1, 1))
    }
}
