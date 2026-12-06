package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.IceCandidateData
import com.fabledsword.roundtable.models.wire.SdpDescription
import com.fabledsword.roundtable.models.wire.VoiceSignalData
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class VoiceCallStateTest {
    @Test
    fun `mergeParticipant fills identity from an sdp frame`() {
        val data = VoiceSignalData(
            sdp = SdpDescription("offer", "v=0"),
            name = "Al",
            avatarPath = "/a.png",
            muted = true,
        )
        val merged = mergeParticipant(null, "u2", data)
        assertEquals(CallParticipant(id = "u2", name = "Al", avatarPath = "/a.png", muted = true), merged)
    }

    @Test
    fun `a candidate-only frame keeps existing identity and mute`() {
        val prior = CallParticipant(id = "u2", name = "Al", avatarPath = "/a.png", muted = true)
        val merged = mergeParticipant(prior, "u2", VoiceSignalData(candidate = IceCandidateData("cand")))
        assertEquals(prior, merged)
    }

    @Test
    fun `a standalone mute frame flips mute but keeps identity`() {
        val prior = CallParticipant(id = "u2", name = "Al", avatarPath = "/a.png", muted = true)
        val merged = mergeParticipant(prior, "u2", VoiceSignalData(muted = false))
        assertEquals("Al", merged.name)
        assertEquals(false, merged.muted)
    }
}
