package com.fabledsword.roundtable.voice

/** How the local mic decides when to send audio, mirroring the web client's
 *  three input modes. Push-to-talk uses an on-screen hold button on Android
 *  (no physical key), voice-activity opens the gate on detected speech. */
enum class InputMode { OpenMic, VoiceActivity, PushToTalk }

/** The single source of truth for whether the mic is transmitting right now:
 *  never while muted; otherwise open-mic always sends, push-to-talk sends while
 *  the button is held, and voice-activity sends while the VAD gate is open.
 *  Mirrors the web client's transmitting(). */
internal fun shouldTransmit(
    muted: Boolean,
    mode: InputMode,
    pttHeld: Boolean,
    vadOpen: Boolean,
): Boolean =
    !muted && when (mode) {
        InputMode.OpenMic -> true
        InputMode.PushToTalk -> pttHeld
        InputMode.VoiceActivity -> vadOpen
    }
