package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Reading forwarded messages back out of the HTML the server rendered.
 *
 * The markup here is copied from `posts/render.py::_render_forward`. If that
 * renderer changes shape these tests are where it should be noticed, because
 * nothing else on this client would notice — a card that stops parsing simply
 * flattens into the text and reads as somebody's words with no attribution.
 */
class ForwardedCardTest {

    private fun card(compact: Boolean = false, excerpt: String = "the projector is in the cupboard") =
        """<a class="forward-card${if (compact) " forward-card--compact" else ""}" """ +
            """href="/rooms/room-1?m=msg-1" data-message-id="msg-1">""" +
            """<span class="forward-card-head">Boris in #planning</span>""" +
            """<span class="forward-card-body">$excerpt</span></a>"""

    @Test
    fun `a card yields who said it, where, and the words`() {
        val found = forwardedCards("<p>look</p>${card()}")
        assertEquals(1, found.size)
        assertEquals("msg-1", found[0].messageId)
        assertEquals("room-1", found[0].roomId)
        assertEquals("Boris in #planning", found[0].head)
        assertEquals("the projector is in the cupboard", found[0].excerpt)
        assertFalse(found[0].compact)
    }

    @Test
    fun `the compact class is read as the sizing the server chose`() {
        assertTrue(forwardedCards(card(compact = true))[0].compact)
    }

    @Test
    fun `several cards come back in document order`() {
        val two = card() + card(excerpt = "second")
        val found = forwardedCards(two)
        assertEquals(2, found.size)
        assertEquals("the projector is in the cupboard", found[0].excerpt)
        assertEquals("second", found[1].excerpt)
    }

    @Test
    fun `escaped words are turned back before anyone reads them`() {
        val found = forwardedCards(card(excerpt = "Ana &amp; Boris said &quot;no&quot;"))
        assertEquals("""Ana & Boris said "no"""", found[0].excerpt)
    }

    @Test
    fun `a card without a message id is not a card`() {
        val orphan = """<a class="forward-card" href="/rooms/room-1?m=msg-1">""" +
            """<span class="forward-card-head">Boris</span></a>"""
        assertTrue(forwardedCards(orphan).isEmpty())
    }

    @Test
    fun `a link card is left alone`() {
        val other = """<a class="link-card" href="https://example.test" data-card-url="x">hi</a>"""
        assertTrue(forwardedCards(other).isEmpty())
        assertEquals(other, stripForwards(other))
    }

    @Test
    fun `stripping leaves the senders own words and takes the quotation`() {
        val body = "<p>look at this</p>${card()}"
        val left = stripForwards(body)
        assertEquals("<p>look at this</p>", left)
        assertFalse(left.contains("projector"))
    }

    @Test
    fun `a card with no excerpt still parses`() {
        val pictureOnly = """<a class="forward-card" href="/rooms/room-1?m=msg-1" """ +
            """data-message-id="msg-1"><span class="forward-card-head">Boris</span></a>"""
        val found = forwardedCards(pictureOnly)
        assertEquals(1, found.size)
        assertEquals("", found[0].excerpt)
        assertEquals("Boris", found[0].head)
    }
}
