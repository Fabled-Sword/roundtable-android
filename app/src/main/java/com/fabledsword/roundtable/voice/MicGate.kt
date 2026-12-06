package com.fabledsword.roundtable.voice

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Owns the local-mic transmit decision for one call. It composes the current mute
 * state, [InputMode], push-to-talk hold, and the [VadGate] into a single
 * [shouldTransmit] result and applies it to the engine's local track (which is
 * shared across every peer). A polling loop drives the VAD and reports self-speaking
 * (transmitting and above the speaking floor) via [onSpeaking] so the UI can show a
 * ring. Runs on the supplied [scope] (the controller's Main scope); [close] stops it.
 */
internal class MicGate(
    private val engine: VoiceEngine,
    private val scope: CoroutineScope,
    private val onSpeaking: (Boolean) -> Unit,
) {
    private var muted = false
    private var mode = InputMode.OpenMic
    private var pttHeld = false
    private var vadOpen = false
    private var loop: Job? = null

    fun start() {
        apply()
        loop = scope.launch { runLoop() }
    }

    fun setMuted(value: Boolean) {
        muted = value
        apply()
    }

    fun setMode(value: InputMode) {
        mode = value
        if (value != InputMode.VoiceActivity) vadOpen = false
        apply()
    }

    fun setPttHeld(held: Boolean) {
        pttHeld = held
        apply()
    }

    fun close() {
        loop?.cancel()
        loop = null
    }

    private suspend fun runLoop() {
        val vad = VadGate()
        while (true) {
            delay(VadGate.INTERVAL_MS)
            val level = engine.inputLevel()
            vadOpen = mode == InputMode.VoiceActivity && vad.update(level, SystemClock.elapsedRealtime())
            apply()
            onSpeaking(isTransmitting() && level > SPEAKING_RMS)
        }
    }

    private fun apply() = engine.setTransmitting(isTransmitting())

    private fun isTransmitting() = shouldTransmit(muted, mode, pttHeld, vadOpen)
}
