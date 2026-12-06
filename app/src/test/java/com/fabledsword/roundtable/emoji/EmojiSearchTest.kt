package com.fabledsword.roundtable.emoji

import com.fabledsword.roundtable.models.wire.CustomEmoji
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Finding an emoji by name. The web answers these the same way — see
 *  frontend/src/utils/emojiData.ts. */
class EmojiSearchTest {

    private val catalogue = listOf(
        UnicodeEmoji("😄", "smile"),
        UnicodeEmoji("😊", "smiling face with smiling eyes"),
        UnicodeEmoji("😁", "beaming face with smiling eyes"),
        UnicodeEmoji("🔥", "fire"),
        UnicodeEmoji("🚒", "fire engine"),
    )

    // The obvious answer must not be buried under everything that merely
    // mentions the word.
    @Test
    fun `names that start with the query lead`() {
        val found = searchEmoji(catalogue, "smil").map { it.glyph }
        assertEquals(listOf("😄", "😊", "😁"), found)
    }

    @Test
    fun `matching is case-insensitive and ignores stray spaces`() {
        assertEquals(searchEmoji(catalogue, "FIRE"), searchEmoji(catalogue, "  fire "))
        assertTrue(searchEmoji(catalogue, "  FIRE ").isNotEmpty())
    }

    // Three thousand glyphs is not a result — the picker shows a curated set
    // when nobody has typed.
    @Test
    fun `an empty query finds nothing rather than everything`() {
        assertEquals(emptyList(), searchEmoji(catalogue, ""))
        assertEquals(emptyList(), searchEmoji(catalogue, "   "))
    }

    @Test
    fun `no match is an empty list, not a guess`() {
        assertEquals(emptyList(), searchEmoji(catalogue, "aubergine"))
    }

    @Test
    fun `the limit is honoured`() {
        assertEquals(2, searchEmoji(catalogue, "s", limit = 2).size)
    }

    private fun custom(shortcode: String, name: String = "") =
        CustomEmoji(id = shortcode, shortcode = shortcode, name = name, url = "/media/$shortcode.webp")

    private val theirs = listOf(custom("partyblob"), custom("rt", name = "Roundtable logo"), custom("alpaca"))

    // A server's custom set is the one thing here that is THEIRS — browsing it
    // must not require guessing its name first.
    @Test
    fun `an empty query returns every custom emoji, sorted`() {
        assertEquals(listOf("alpaca", "partyblob", "rt"), searchCustom(theirs, "").map { it.shortcode })
    }

    @Test
    fun `a custom emoji is findable by shortcode or by name`() {
        assertEquals(listOf("partyblob"), searchCustom(theirs, "blob").map { it.shortcode })
        assertEquals(listOf("rt"), searchCustom(theirs, "roundtable").map { it.shortcode })
    }

    @Test
    fun `no custom match is empty`() {
        assertEquals(emptyList(), searchCustom(theirs, "nothing here"))
    }
}
