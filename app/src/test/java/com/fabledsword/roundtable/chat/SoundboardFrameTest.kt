package com.fabledsword.roundtable.chat

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Decoding a fired clip.
 *
 * There is no server in the voice media path, so this frame *is* the delivery —
 * a frame that fails to decode is a sound nobody hears, with nothing on screen
 * to say why.
 */
class SoundboardFrameTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(raw: String) = parseRealtimeEvent(json, raw)

    @Test
    fun `decodes a fired clip`() {
        val event = parse(
            """{"type":"soundboard","room_id":"r1","clip_id":"c1",
               "label":"airhorn","url":"/media/2026/08/x.mp3","by":"Alice"}""",
        )
        assertTrue(event is RealtimeEvent.Soundboard)
        val clip = event as RealtimeEvent.Soundboard
        assertEquals("r1", clip.roomId)
        assertEquals("/media/2026/08/x.mp3", clip.url)
        assertEquals("Alice", clip.by)
    }

    // The url is what gets played. A frame without one is not worth acting on,
    // but it must not take the socket down either — it decodes, and playback
    // declines it.
    @Test
    fun `survives a frame with no audio`() {
        val event = parse("""{"type":"soundboard","room_id":"r1","clip_id":"c1"}""")
        assertTrue(event is RealtimeEvent.Soundboard)
        assertNull((event as RealtimeEvent.Soundboard).url)
    }

    // Room-scoped like every other RealtimeEvent, because a clip fired in one
    // channel must not play for someone sitting in another.
    @Test
    fun `a frame without a room is refused`() {
        assertNull(parse("""{"type":"soundboard","clip_id":"c1","url":"/media/x.mp3"}"""))
        assertNull(parse("""{"type":"soundboard","room_id":"r1"}"""))
    }

    @Test
    fun `other frames are untouched`() {
        assertNull(parse("""{"type":"presence","user_id":"u1","online":true}"""))
        assertTrue(parse("""{"type":"typing","room_id":"r1","user_id":"u1"}""") is RealtimeEvent.Typing)
    }
}
