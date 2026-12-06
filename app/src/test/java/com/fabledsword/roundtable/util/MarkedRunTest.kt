package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * What somebody typed, turned into the marks the server renders.
 *
 * The web has had this since it was built — TipTap's StarterKit ships input
 * rules — so the interesting cases here are the ones where a delimiter is NOT
 * formatting: asterisks people meant literally, and text that only looks like a
 * pair. Getting those wrong is worse than having no marks at all, because it
 * eats characters somebody deliberately typed.
 */
class MarkedRunTest {

    private fun runs(text: String) = markedRuns(text).map { it.text to it.marks }

    @Test
    fun `plain text is one unmarked run`() {
        assertEquals(listOf("just words" to emptyList<String>()), runs("just words"))
    }

    @Test
    fun `each delimiter becomes its mark`() {
        assertEquals(listOf("loud" to listOf("bold")), runs("**loud**"))
        assertEquals(listOf("soft" to listOf("italic")), runs("*soft*"))
        assertEquals(listOf("gone" to listOf("strike")), runs("~~gone~~"))
        assertEquals(listOf("x = 1" to listOf("code")), runs("`x = 1`"))
        assertEquals(listOf("she dies" to listOf("spoiler")), runs("||she dies||"))
    }

    @Test
    fun `bold wins over italic on the same asterisks`() {
        // Scanned shortest-first, `**loud**` reads as two empty italic runs.
        assertEquals(listOf("loud" to listOf("bold")), runs("**loud**"))
    }

    @Test
    fun `marks sit inside the text around them`() {
        assertEquals(
            listOf("say " to emptyList(), "that" to listOf("bold"), " again" to emptyList<String>()),
            runs("say **that** again"),
        )
    }

    @Test
    fun `marks nest`() {
        // `||**secret**||` is a covered BOLD run, not a covered literal one.
        assertEquals(listOf("secret" to listOf("spoiler", "bold")), runs("||**secret**||"))
    }

    @Test
    fun `nothing is marked up inside code`() {
        // The whole point of code is that the characters are shown as written.
        assertEquals(listOf("**not bold**" to listOf("code")), runs("`**not bold**`"))
    }

    @Test
    fun `an unclosed delimiter is just characters`() {
        assertEquals(listOf("2 * 3 = 6" to emptyList<String>()), runs("2 * 3 = 6"))
        assertEquals(listOf("**never closed" to emptyList<String>()), runs("**never closed"))
    }

    @Test
    fun `an empty pair is characters somebody typed`() {
        // Not an empty bold run — `****` is four asterisks.
        assertEquals(listOf("****" to emptyList<String>()), runs("****"))
        assertEquals(listOf("a ** b" to emptyList<String>()), runs("a ** b"))
    }

    @Test
    fun `arithmetic survives`() {
        // The case a naive parser gets wrong: two asterisks with spaces around
        // them are a sum, and reading them as italics eats the spaces AND the
        // characters. This is what the flanking rule is for.
        assertEquals(listOf("3 * 4 * 5" to emptyList<String>()), runs("3 * 4 * 5"))
        assertEquals(listOf("a * b" to emptyList<String>()), runs("a * b"))
    }

    @Test
    fun `a delimiter only opens against a non-space`() {
        // `** loud**` is not bold — somebody typed asterisks and then a space.
        assertEquals(listOf("** loud**" to emptyList<String>()), runs("** loud**"))
        // ...and only closes against one.
        assertEquals(listOf("**loud **" to emptyList<String>()), runs("**loud **"))
    }

    @Test
    fun `stored html comes back as the delimiters that made it`() {
        // The round trip that matters: type it, send it, edit it, and what is
        // in the field is what you typed. Without this the phone would gain
        // marks on the way out and lose them on the way back in.
        assertEquals("**loud**", withMarkDelimiters("<strong>loud</strong>"))
        assertEquals("*soft*", withMarkDelimiters("<em>soft</em>"))
        assertEquals("~~gone~~", withMarkDelimiters("<s>gone</s>"))
        assertEquals("`x = 1`", withMarkDelimiters("<code>x = 1</code>"))
        assertEquals("||she dies||", withMarkDelimiters(SPOILER_HTML))
    }

    @Test
    fun `a nested mark comes back nested`() {
        assertEquals("||**secret**||", withMarkDelimiters(NESTED_HTML))
    }

    @Test
    fun `what comes out of the html parses back to the same marks`() {
        assertEquals(
            listOf("say " to emptyList(), "that" to listOf("bold"), " again" to emptyList<String>()),
            runs(withMarkDelimiters("say <strong>that</strong> again")),
        )
    }

    @Test
    fun `two separate runs on one line`() {
        assertEquals(
            listOf(
                "a" to listOf("bold"),
                " and " to emptyList(),
                "b" to listOf("italic"),
            ),
            runs("**a** and *b*"),
        )
    }

    private companion object {
        const val SPOILER_HTML = "<span class=\"spoiler\">she dies</span>"
        const val NESTED_HTML = "<span class=\"spoiler\"><strong>secret</strong></span>"
    }
}
