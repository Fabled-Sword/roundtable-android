package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The disclosure is written on the server and drawn here, which
 * makes decoding it the seam where this app can silently stop showing the one
 * page it exists to show.
 *
 * These are not schema tests for their own sake. Each one is a way the payload
 * could change on a server this app has not been rebuilt against — and the app
 * must degrade to "renders less" rather than to "throws, shows nothing, and the
 * member never learns what happens to their photographs".
 */
class WelcomeDecodeTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `a section the app has never heard of still decodes`() {
        // The whole reason every section carries the same shape: the server can
        // add one and neither client needs rebuilding. If an unfamiliar `key` or
        // `tone` threw, that promise would be false and the copy unshippable.
        val decoded = json.decodeFromString<DisclosureSection>(
            """{"key":"something_new","heading":"Later","tone":"whatever_comes_next",
               "paragraphs":["a"],"items":[{"title":"t","body":"b"}]}""",
        )

        assertEquals("something_new", decoded.key)
        assertEquals("whatever_comes_next", decoded.tone)
        assertEquals(1, decoded.items.size)
    }

    @Test
    fun `a section that omits its lists decodes to empty ones, not to a crash`() {
        val decoded = json.decodeFromString<DisclosureSection>("""{"key":"why","heading":"Why"}""")

        assertTrue(decoded.paragraphs.isEmpty())
        assertTrue(decoded.items.isEmpty())
    }

    @Test
    fun `an absent operator intro is null rather than the string null`() {
        val decoded = json.decodeFromString<Welcome>("""{"version":2,"needs_ack":true}""")

        assertEquals(null, decoded.intro)
        assertTrue(decoded.needsAck)
    }

    @Test
    fun `needs_ack is read off the wire, never inferred`() {
        // The server decides whether a member is behind. A client that could
        // answer that about itself is a first-run screen that can silently never
        // appear — so the snake_case name has to bind, and a typo here would
        // default it to false and show the disclosure to nobody.
        val decoded = json.decodeFromString<Welcome>("""{"version":9,"needs_ack":true}""")

        assertTrue(decoded.needsAck)
        assertEquals(9, decoded.version)
    }

    @Test
    fun `the caveat tone survives the round trip`() {
        // `caveat` marks the half of the page that takes something back. If it
        // arrived as anything else the section would be drawn as quietly as the
        // reassuring ones, which is the misreading the page exists to prevent.
        val decoded = json.decodeFromString<Disclosure>(
            """{"title":"T","lede":"L","footer":"F","sections":[
                 {"key":"does_not","heading":"H","tone":"caveat","paragraphs":[],"items":[]}]}""",
        )

        assertEquals(DisclosureSection.TONE_CAVEAT, decoded.sections.single().tone)
    }
}
