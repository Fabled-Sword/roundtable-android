package com.fabledsword.roundtable.voice

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TransmitPolicyTest {
    @Test
    fun `muted never transmits regardless of mode`() {
        assertFalse(shouldTransmit(muted = true, mode = InputMode.OpenMic, pttHeld = true, vadOpen = true))
    }

    @Test
    fun `open mic transmits whenever unmuted`() {
        assertTrue(shouldTransmit(muted = false, mode = InputMode.OpenMic, pttHeld = false, vadOpen = false))
    }

    @Test
    fun `push to talk transmits only while held`() {
        assertFalse(shouldTransmit(muted = false, mode = InputMode.PushToTalk, pttHeld = false, vadOpen = true))
        assertTrue(shouldTransmit(muted = false, mode = InputMode.PushToTalk, pttHeld = true, vadOpen = false))
    }

    @Test
    fun `voice activity transmits only while the gate is open`() {
        assertFalse(shouldTransmit(muted = false, mode = InputMode.VoiceActivity, pttHeld = true, vadOpen = false))
        assertTrue(shouldTransmit(muted = false, mode = InputMode.VoiceActivity, pttHeld = false, vadOpen = true))
    }
}
