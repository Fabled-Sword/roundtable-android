package com.fabledsword.roundtable.voice

/**
 * Voice-activity gate: given a stream of RMS mic levels (0..1) it decides when the
 * mic should open, adapting to background noise. Mirrors the web client's VAD — the
 * gate opens above an adaptive threshold (noise floor × [OPEN_FACTOR], but never
 * below [ABS_FLOOR]), and closes only after the level stays below noise floor ×
 * [CLOSE_FACTOR] for [HANGOVER_MS] (so short pauses in speech don't clip). The noise
 * floor tracks the ambient level via an EMA while the gate is closed. Not
 * thread-safe: [update] is called from a single polling loop.
 */
internal class VadGate {
    private var noiseFloor = INITIAL_FLOOR
    private var open = false
    private var belowSinceMs = 0L

    /** Feed the latest [level] at [nowMs] (a monotonic clock); returns gate-open. */
    fun update(level: Float, nowMs: Long): Boolean {
        val openThreshold = (noiseFloor * OPEN_FACTOR).coerceAtLeast(ABS_FLOOR)
        val closeThreshold = noiseFloor * CLOSE_FACTOR
        if (level >= openThreshold) {
            open = true
            belowSinceMs = 0L
        } else if (open && level < closeThreshold) {
            if (belowSinceMs == 0L) belowSinceMs = nowMs
            if (nowMs - belowSinceMs >= HANGOVER_MS) open = false
        } else if (open) {
            belowSinceMs = 0L // between thresholds → hold open, restart the hangover
        }
        if (!open) {
            noiseFloor = (noiseFloor * (1f - ADAPT) + level * ADAPT).coerceIn(FLOOR_MIN, FLOOR_MAX)
        }
        return open
    }

    companion object {
        /** VAD poll cadence in ms — matches the web client's 75ms interval. */
        const val INTERVAL_MS = 75L
        private const val ABS_FLOOR = 0.008f
        private const val OPEN_FACTOR = 2.2f
        private const val CLOSE_FACTOR = 1.5f
        private const val HANGOVER_MS = 250L
        private const val ADAPT = 0.06f
        private const val FLOOR_MIN = 0.004f
        private const val FLOOR_MAX = 0.2f
        private const val INITIAL_FLOOR = 0.01f
    }
}
