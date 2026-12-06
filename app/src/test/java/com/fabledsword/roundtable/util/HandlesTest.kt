package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HandlesTest {
    @Test
    fun `slugify lowercases and drops unsupported characters`() {
        assertEquals("janedoe", Handles.slugify("Jane Doe!"))
    }

    @Test
    fun `slugify keeps underscores and hyphens`() {
        assertEquals("jane_doe-1", Handles.slugify("Jane_Doe-1"))
    }

    @Test
    fun `slugify caps length at the maximum`() {
        assertEquals(Handles.MAX_LENGTH, Handles.slugify("a".repeat(40)).length)
    }

    @Test
    fun `a normal handle is valid`() {
        assertTrue(Handles.isValid("jane_doe"))
        assertTrue(Handles.isValid("a1"))
    }

    @Test
    fun `a single character is too short`() {
        assertFalse(Handles.isValid("a"))
    }

    @Test
    fun `leading or trailing punctuation is invalid`() {
        assertFalse(Handles.isValid("_jane"))
        assertFalse(Handles.isValid("jane-"))
    }

    @Test
    fun `uppercase is invalid`() {
        assertFalse(Handles.isValid("Jane"))
    }
}
