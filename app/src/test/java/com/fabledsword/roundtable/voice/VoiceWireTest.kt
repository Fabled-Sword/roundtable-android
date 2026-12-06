package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.PublicConfig
import com.fabledsword.roundtable.models.wire.TurnCredentials
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoiceWireTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `public config parses voice fields and STUN ice servers`() {
        val raw = """
            {"registration_mode":"invite","voice_enabled":true,"voice_turn_available":true,
             "ice_servers":[{"urls":["stun:stun.l.google.com:19302","stun:stun1.l.google.com:19302"]}]}
        """.trimIndent()
        val config = json.decodeFromString(PublicConfig.serializer(), raw)
        assertTrue(config.voiceEnabled)
        assertTrue(config.voiceTurnAvailable)
        assertEquals(1, config.iceServers.size)
        assertEquals("stun:stun.l.google.com:19302", config.iceServers.first().urls.first())
    }

    @Test
    fun `voice fields default off when absent (older server)`() {
        val config = json.decodeFromString(PublicConfig.serializer(), """{"registration_mode":"open"}""")
        assertEquals(false, config.voiceEnabled)
        assertEquals(false, config.voiceTurnAvailable)
        assertTrue(config.iceServers.isEmpty())
    }

    @Test
    fun `turn credentials parse the coturn REST fields`() {
        val raw = """
            {"username":"1799999999:u1","credential":"abc123==","ttl":43200,
             "urls":["turn:relay.example.org:3478"]}
        """.trimIndent()
        val creds = json.decodeFromString(TurnCredentials.serializer(), raw)
        assertEquals("1799999999:u1", creds.username)
        assertEquals("abc123==", creds.credential)
        assertEquals(43200L, creds.ttl)
        assertEquals("turn:relay.example.org:3478", creds.urls.first())
    }
}
