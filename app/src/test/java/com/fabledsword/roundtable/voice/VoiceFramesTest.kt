package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.IceCandidateData
import com.fabledsword.roundtable.models.wire.SdpDescription
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.models.wire.VoiceSignalData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VoiceFramesTest {
    // Mirror the app's Json (di/AppModule): explicitNulls=false so absent nullable
    // fields are omitted on the wire, which the encode assertions below rely on.
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun `voice-peers parses the bare id list`() {
        val frame = parseVoiceFrame(json, """{"type":"voice-peers","room_id":"r1","peers":["u2","u3"]}""")
        assertEquals(VoiceInbound.Peers("r1", listOf("u2", "u3")), frame)
    }

    @Test
    fun `peer joined and left parse their user id`() {
        assertEquals(
            VoiceInbound.PeerJoined("r1", "u2"),
            parseVoiceFrame(json, """{"type":"voice-peer-joined","room_id":"r1","user_id":"u2"}"""),
        )
        assertEquals(
            VoiceInbound.PeerLeft("r1", "u2"),
            parseVoiceFrame(json, """{"type":"voice-peer-left","room_id":"r1","user_id":"u2"}"""),
        )
    }

    @Test
    fun `voice-signal maps the from field and decodes an sdp payload`() {
        val raw = """
            {"type":"voice-signal","room_id":"r1","from":"u2",
             "data":{"sdp":{"type":"offer","sdp":"v=0"},"name":"Al","avatarPath":"/a.png","muted":true}}
        """.trimIndent()
        val frame = parseVoiceFrame(json, raw)
        assertIs<VoiceInbound.Signal>(frame)
        assertEquals("u2", frame.from)
        assertEquals("offer", frame.data.sdp?.type)
        assertEquals("Al", frame.data.name)
        assertEquals(true, frame.data.muted)
    }

    @Test
    fun `voice-signal decodes an ice candidate payload`() {
        val raw = """
            {"type":"voice-signal","room_id":"r1","from":"u2",
             "data":{"candidate":{"candidate":"cand","sdpMid":"0","sdpMLineIndex":0}}}
        """.trimIndent()
        val frame = parseVoiceFrame(json, raw)
        assertIs<VoiceInbound.Signal>(frame)
        assertEquals("cand", frame.data.candidate?.candidate)
        assertEquals("0", frame.data.candidate?.sdpMid)
        assertNull(frame.data.sdp)
    }

    @Test
    fun `kicked, force-muted and error parse their fields`() {
        assertEquals(
            VoiceInbound.Kicked("r1", "mod1"),
            parseVoiceFrame(json, """{"type":"voice-kicked","room_id":"r1","by":"mod1"}"""),
        )
        assertEquals(
            VoiceInbound.ForceMuted("r1", "mod1"),
            parseVoiceFrame(json, """{"type":"voice-force-muted","room_id":"r1","by":"mod1"}"""),
        )
        assertEquals(
            VoiceInbound.Error("r1", "not_a_member"),
            parseVoiceFrame(json, """{"type":"voice-error","room_id":"r1","error":"not_a_member"}"""),
        )
    }

    @Test
    fun `voice-presence parses the participant identity objects`() {
        val raw = """
            {"type":"voice-presence","room_id":"r1",
             "participants":[{"id":"u2","name":"Al","handle":"al","avatarPath":"/a.png"},
                             {"id":"u3","name":"Bo"}]}
        """.trimIndent()
        val frame = parseVoiceFrame(json, raw)
        assertIs<VoiceInbound.Presence>(frame)
        assertEquals(2, frame.participants.size)
        // The handle is what makes a roster face a route to a profile; an entry
        // without one is still a valid roster entry, just not a link.
        assertEquals(VoiceParticipant("u2", "Al", "al", "/a.png"), frame.participants.first())
        assertEquals("", frame.participants[1].handle)
        assertNull(frame.participants[1].avatarPath)
    }

    @Test
    fun `non-voice and malformed frames parse to null`() {
        assertNull(parseVoiceFrame(json, """{"type":"message","room_id":"r1","message":{"id":"m1"}}"""))
        assertNull(parseVoiceFrame(json, """{"type":"voice-peers","peers":[]}""")) // no room_id
        assertNull(parseVoiceFrame(json, "not json"))
    }

    @Test
    fun `applyPresence adds a roster and an empty roster removes the room`() {
        val added = applyPresence(emptyMap(), VoiceInbound.Presence("r1", listOf(VoiceParticipant("u2", "Al"))))
        assertEquals(1, added["r1"]?.size)
        val cleared = applyPresence(added, VoiceInbound.Presence("r1", emptyList()))
        assertTrue(cleared.isEmpty())
    }

    @Test
    fun `signal data encodes to the web camelCase keys, omitting absent fields`() {
        val data = VoiceSignalData(
            sdp = SdpDescription("answer", "v=0"),
            name = "Al",
            avatarPath = "/a.png",
            muted = false,
        )
        val obj = json.encodeToJsonElement(VoiceSignalData.serializer(), data) as JsonObject
        assertTrue(obj.containsKey("sdp"))
        assertTrue(obj.containsKey("avatarPath"))
        assertTrue(obj.containsKey("muted"))
        assertTrue(!obj.containsKey("candidate")) // null field omitted
        val cand = VoiceSignalData(candidate = IceCandidateData("cand", sdpMid = "0", sdpMLineIndex = 0))
        val candObj = json.encodeToJsonElement(VoiceSignalData.serializer(), cand) as JsonObject
        assertTrue(candObj.containsKey("candidate"))
        assertTrue(!candObj.containsKey("sdp"))
    }
}
