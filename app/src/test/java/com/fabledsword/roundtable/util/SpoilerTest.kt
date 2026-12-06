package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Covering happens to the HTML, before Android flattens it.
 *
 * `HtmlCompat.fromHtml` drops the class that marks a spoiler and returns the
 * hidden words as ordinary text, so anything that reads a body without covering
 * it first shows exactly what the author meant to hide. These tests pin the two
 * halves of the guard: what counts as covered, and that the words don't survive.
 */
class SpoilerTest {

    private val covered =
        """<p>the twist: <span class="spoiler" role="button" tabindex="0">she dies</span></p>"""

    @Test
    fun `a covered run is replaced, not merely unstyled`() {
        val out = coverSpoilers(covered)
        assertFalse(out.contains("she dies"))
        assertTrue(out.contains("spoiler"))
    }

    @Test
    fun `the sentence around it survives`() {
        assertEquals("<p>the twist: spoiler</p>", coverSpoilers(covered))
    }

    @Test
    fun `an ordinary body is untouched`() {
        val plain = "<p>nothing hidden here</p>"
        assertEquals(plain, coverSpoilers(plain))
        assertFalse(hasSpoiler(plain))
    }

    @Test
    fun `a covered picture counts as a spoiler`() {
        assertTrue(hasSpoiler("""<img src="/media/x.webp" class="spoiler">"""))
    }

    @Test
    fun `a covered picture is not fetched until it is asked for`() {
        // Not "loaded and blurred": Modifier.blur is a no-op below API 31, which
        // would leak the picture on exactly the devices least likely to be tested.
        val html = """<img src="/media/a.webp"><img src="/media/b.webp" class="spoiler">"""
        assertEquals(listOf("/media/a.webp"), inlineImageSrcs(html))
        assertEquals(
            listOf("/media/a.webp", "/media/b.webp"),
            inlineImageSrcs(html, revealSpoilers = true),
        )
    }
}
