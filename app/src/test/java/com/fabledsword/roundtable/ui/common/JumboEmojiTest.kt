package com.fabledsword.roundtable.ui.common

import com.fabledsword.roundtable.models.wire.CustomEmoji
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** An emoji-only message renders large — "sending an emoji as the whole message
 *  and seeing it large". The predicate is subtle enough
 *  to be worth pinning down here rather than eyeballing on a device. */
class JumboEmojiTest {
    private val registry = mapOf(
        "partyblob" to CustomEmoji(id = "1", shortcode = "partyblob", url = "/media/e/party.webp"),
    )

    @Test
    fun `counts a lone emoji`() {
        assertEquals(1, jumboEmojiCount("🎉", registry))
    }

    @Test
    fun `ignores whitespace between emoji`() {
        assertEquals(3, jumboEmojiCount(" 🎉  🔥\n👍 ", registry))
    }

    @Test
    fun `a known shortcode counts as one emoji`() {
        assertEquals(2, jumboEmojiCount(":partyblob: 🎉", registry))
    }

    // It renders as its own text, so the message is text — not emoji-only.
    @Test
    fun `an unknown shortcode disqualifies the message`() {
        assertNull(jumboEmojiCount(":nosuchthing:", registry))
    }

    @Test
    fun `any letter disqualifies the message`() {
        assertNull(jumboEmojiCount("🎉 nice", registry))
        assertNull(jumboEmojiCount("a", registry))
    }

    // The whole point of counting code points rather than chars: a skin-toned
    // wave is ONE emoji made of a base plus a modifier, and a family is one
    // made of several people joined by ZWJ.
    @Test
    fun `a modifier does not count as a second emoji`() {
        assertEquals(1, jumboEmojiCount("👋🏽", registry))
    }

    @Test
    fun `a ZWJ sequence is one emoji`() {
        assertEquals(1, jumboEmojiCount("👩‍👩‍👧‍👦", registry))
    }

    // Past a handful it's a wall rather than a gesture, so it falls back to
    // body size — which is also what makes a wall of thirty impossible.
    @Test
    fun `too many emoji fall back to normal size`() {
        assertEquals(5, jumboEmojiCount("🎉🎉🎉🎉🎉", registry))
        assertNull(jumboEmojiCount("🎉🎉🎉🎉🎉🎉", registry))
    }

    // A flag is a PAIR of regional indicators, so a naive count says two.
    @Test
    fun `a flag is one emoji`() {
        assertEquals(1, jumboEmojiCount("🇬🇧", registry))
        assertEquals(2, jumboEmojiCount("🇬🇧🇯🇵", registry))
    }

    @Test
    fun `empty and whitespace-only are not jumbo`() {
        assertNull(jumboEmojiCount("", registry))
        assertNull(jumboEmojiCount("   ", registry))
    }
}
