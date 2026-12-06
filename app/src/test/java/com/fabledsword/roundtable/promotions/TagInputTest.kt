package com.fabledsword.roundtable.promotions

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** Reading a comma-separated tag field mid-type. */
class TagInputTest {

    @Test
    fun `the fragment being typed is what follows the last comma`() {
        assertEquals("pla", typingFragment("music, pla"))
    }

    @Test
    fun `an empty field is typing nothing`() {
        assertEquals("", typingFragment(""))
    }

    // The moment just after a tag was accepted. Suggesting against no letters
    // would be guessing.
    @Test
    fun `a field ending in a comma is typing nothing`() {
        assertEquals("", typingFragment("music, "))
    }

    @Test
    fun `the first tag is a fragment too, with no comma before it`() {
        assertEquals("mus", typingFragment("mus"))
    }

    // The server collapses internal whitespace but keeps it, so this is one tag.
    @Test
    fun `a multi-word tag survives as one fragment`() {
        assertEquals("board games", typingFragment("music, board games"))
    }

    @Test
    fun `settled tags are everything before the last comma`() {
        assertEquals(listOf("music", "plans"), chosenTags("music, plans, wha"))
    }

    @Test
    fun `nothing is settled until the first comma`() {
        assertEquals(emptyList(), chosenTags("music"))
    }

    // Compared against suggestions, which the server stores lowercased — so a
    // member who typed `Music` must not be offered `music` again.
    @Test
    fun `settled tags are lowercased to match what the server stores`() {
        assertEquals(listOf("music"), chosenTags("Music, pla"))
    }

    @Test
    fun `empty entries from stray commas are dropped`() {
        assertEquals(listOf("music"), chosenTags("music, , , pla"))
    }

    @Test
    fun `accepting a suggestion replaces the fragment it completes`() {
        assertEquals("music, plans, ", applyTagSuggestion("music, pla", "plans"))
    }

    @Test
    fun `accepting the first suggestion leaves just it`() {
        assertEquals("plans, ", applyTagSuggestion("pla", "plans"))
    }

    // Trailing ", " means the next tag can be typed without reaching for a
    // comma — a keystroke the member would otherwise have to know about.
    @Test
    fun `the field is left ready for the next tag`() {
        assertEquals("music, ", applyTagSuggestion("", "music"))
    }

    @Test
    fun `accepting after a comma appends rather than replacing`() {
        assertEquals("music, plans, ", applyTagSuggestion("music, ", "plans"))
    }

    @Test
    fun `stray commas do not survive into the rebuilt field`() {
        assertEquals("music, plans, ", applyTagSuggestion("music, , pla", "plans"))
    }
}
