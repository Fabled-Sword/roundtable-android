package com.fabledsword.roundtable.chat

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class RealtimeEventTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `message frame parses to MessageNew with its message`() {
        val raw = """{"type":"message","room_id":"r1","message":{"id":"m1","room_id":"r1","body_html":"<p>hi</p>"}}"""
        val event = parseRealtimeEvent(json, raw)
        assertIs<RealtimeEvent.MessageNew>(event)
        assertEquals("r1", event.roomId)
        assertEquals("m1", event.message.id)
    }

    @Test
    fun `edited frame parses to MessageEdited`() {
        val raw = """{"type":"message_edited","room_id":"r1","message":{"id":"m1","room_id":"r1","edited":true}}"""
        val event = parseRealtimeEvent(json, raw)
        assertIs<RealtimeEvent.MessageEdited>(event)
        assertEquals("m1", event.message.id)
    }

    @Test
    fun `deleted, typing, and read frames parse`() {
        assertEquals(
            RealtimeEvent.MessageDeleted("r1", "m9"),
            parseRealtimeEvent(json, """{"type":"message_deleted","room_id":"r1","message_id":"m9"}"""),
        )
        assertEquals(
            RealtimeEvent.Typing("r1", "u2"),
            parseRealtimeEvent(json, """{"type":"typing","room_id":"r1","user_id":"u2"}"""),
        )
        assertEquals(
            RealtimeEvent.ReadReceipt("r1", "u2", "2026-01-01T00:00:00Z"),
            parseRealtimeEvent(
                json,
                """{"type":"read","room_id":"r1","user_id":"u2","last_read_at":"2026-01-01T00:00:00Z"}""",
            ),
        )
    }

    @Test
    fun `pinned and unpinned frames parse`() {
        val raw = """{"type":"message_pinned","room_id":"r1","message":{"id":"m1","room_id":"r1","pinned":true}}"""
        val pinned = parseRealtimeEvent(json, raw)
        assertIs<RealtimeEvent.MessagePinned>(pinned)
        assertEquals("m1", pinned.message.id)
        assertEquals(
            RealtimeEvent.MessageUnpinned("r1", "m9"),
            parseRealtimeEvent(json, """{"type":"message_unpinned","room_id":"r1","message_id":"m9"}"""),
        )
    }

    @Test
    fun `room_refresh nudge parses, and without a room resolves to null`() {
        assertEquals(
            RealtimeEvent.RoomRefresh("r1"),
            parseRealtimeEvent(json, """{"type":"room_refresh","room_id":"r1"}"""),
        )
        assertNull(parseRealtimeEvent(json, """{"type":"room_refresh"}"""))
    }

    @Test
    fun `unhandled event types and malformed frames resolve to null`() {
        assertNull(parseRealtimeEvent(json, """{"type":"presence","user_id":"u1","online":true}"""))
        assertNull(parseRealtimeEvent(json, """{"type":"message_deleted","room_id":"r1"}"""))
        assertNull(parseRealtimeEvent(json, "not json at all"))
    }
}
