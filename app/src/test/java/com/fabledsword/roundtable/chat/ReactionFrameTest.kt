package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ReactionSummary
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Decoding a reaction frame, and folding it into what is already on screen.
 *
 * The frame carries counts and no `you`, because it is one payload sent to a
 * whole room and `you` is a different answer for every recipient. These tests
 * pin that split — counts from the server, flags from this device, except the
 * one emoji this device's own account just toggled somewhere else.
 */
class ReactionFrameTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val frame = """
        {"type":"reaction","target_type":"message","target_id":"m1","room_id":"r1",
         "emoji":"🔥","user_id":"u-other","reacted":true,
         "reactions":[{"emoji":"👍","count":2},{"emoji":"🔥","count":1}]}
    """.trimIndent()

    @Test
    fun `decodes a reaction frame`() {
        val update = parseReactionFrame(json, frame)
        assertEquals("message", update?.targetType)
        assertEquals("m1", update?.targetId)
        assertEquals("🔥", update?.emoji)
        assertEquals("u-other", update?.userId)
        assertEquals(true, update?.reacted)
        assertEquals(listOf(ReactionCount("👍", 2), ReactionCount("🔥", 1)), update?.counts)
    }

    @Test
    fun `ignores every other frame on the socket`() {
        assertNull(parseReactionFrame(json, """{"type":"typing","room_id":"r1","user_id":"u1"}"""))
        assertNull(parseReactionFrame(json, "not json at all"))
    }

    @Test
    fun `keeps my flag on an emoji somebody else's frame also mentions`() {
        val update = parseReactionFrame(json, frame)!!
        val merged = applyReactionFrame(
            listOf(ReactionSummary(emoji = "👍", count = 1, you = true)),
            update,
            selfId = "u-me",
        )
        assertEquals(
            listOf(
                ReactionSummary(emoji = "👍", count = 2, you = true),
                ReactionSummary(emoji = "🔥", count = 1, you = false),
            ),
            merged,
        )
    }

    @Test
    fun `takes the flag from the frame when this account is the actor`() {
        // The case that matters for a phone and a browser signed in at once:
        // this device never called the endpoint, so the frame is all it has.
        val update = parseReactionFrame(json, frame)!!
        val merged = applyReactionFrame(emptyList(), update, selfId = "u-other")
        assertEquals(
            listOf(
                ReactionSummary(emoji = "👍", count = 2, you = false),
                ReactionSummary(emoji = "🔥", count = 1, you = true),
            ),
            merged,
        )
    }

    @Test
    fun `drops what the frame no longer lists and trusts its counts`() {
        // Two people can react between renders, and the last one out removes the
        // emoji entirely — the frame is the authority on both.
        val update = parseReactionFrame(
            json,
            """{"type":"reaction","target_type":"post","target_id":"p1","emoji":"👍",
                "user_id":"u-other","reacted":false,"reactions":[{"emoji":"👍","count":3}]}""",
        )!!
        val merged = applyReactionFrame(
            listOf(
                ReactionSummary(emoji = "👍", count = 9, you = false),
                ReactionSummary(emoji = "🎉", count = 1, you = true),
            ),
            update,
            selfId = "u-me",
        )
        assertEquals(listOf(ReactionSummary(emoji = "👍", count = 3, you = false)), merged)
    }
}
