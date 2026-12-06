package com.fabledsword.roundtable.ui.common

import androidx.compose.ui.text.AnnotatedString
import com.fabledsword.roundtable.models.wire.CustomEmoji
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class EmojiTextTest {
    private val registry = mapOf(
        "partyblob" to CustomEmoji(id = "1", shortcode = "partyblob", url = "/media/e/party.webp"),
        "sadcat" to CustomEmoji(id = "2", shortcode = "sadcat", url = "/media/e/sad.webp"),
    )

    @Test
    fun `reports each known shortcode it replaced`() {
        val (_, codes) = splitOnEmoji(AnnotatedString("nice :partyblob: work :sadcat:"), registry)
        assertEquals(listOf("partyblob", "sadcat"), codes)
    }

    // An admin can delete an emoji while reactions and old messages still point
    // at it. Leaving the token as text says what was there; a blank would not.
    @Test
    fun `leaves an unknown shortcode alone`() {
        val text = AnnotatedString("what even is :nosuchthing:")
        val (out, codes) = splitOnEmoji(text, registry)
        assertTrue(codes.isEmpty())
        assertSame(text, out)
    }

    @Test
    fun `keeps the words around a shortcode`() {
        val (out, _) = splitOnEmoji(AnnotatedString("that plan is :partyblob: good"), registry)
        assertTrue(out.text.startsWith("that plan is "))
        assertTrue(out.text.endsWith(" good"))
    }

    // The same emoji twice needs one inline-content entry, not two — the map is
    // keyed by shortcode, so a duplicate would silently overwrite itself.
    @Test
    fun `dedupes a repeated shortcode`() {
        val (_, codes) = splitOnEmoji(AnnotatedString(":partyblob: :partyblob:"), registry)
        assertEquals(listOf("partyblob"), codes)
    }

    @Test
    fun `is a no-op for text with no shortcodes`() {
        val text = AnnotatedString("just words, and a colon: here")
        val (out, codes) = splitOnEmoji(text, registry)
        assertTrue(codes.isEmpty())
        assertSame(text, out)
    }
}
