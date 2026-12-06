package com.fabledsword.roundtable.voice

import android.media.AudioFormat
import org.webrtc.audio.JavaAudioDeviceModule
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** RMS threshold (0..1) above which a participant is treated as speaking, and the
 *  poll cadence for the speaking meters — parity with the web client's SPEAKING_RMS
 *  and 250ms interval. */
internal const val SPEAKING_RMS = 0.02f
internal const val SPEAKING_INTERVAL_MS = 250L

/** Root-mean-square of a 16-bit-PCM buffer, normalized to 0..1 (0 for other
 *  encodings, which we never request). Called on the ADM recording thread for each
 *  ~10ms mic buffer, so it stays a single cheap pass. Drives VAD + speaking meters. */
internal fun rms16(samples: JavaAudioDeviceModule.AudioSamples): Float {
    val data = samples.data
    if (samples.audioFormat != AudioFormat.ENCODING_PCM_16BIT || data.size < BYTES_PER_SAMPLE) {
        return 0f
    }
    var sumSquares = 0.0
    var i = 0
    while (i + 1 < data.size) {
        val sample = (data[i].toInt() and BYTE_MASK) or (data[i + 1].toInt() shl BYTE_SHIFT)
        sumSquares += (sample * sample).toDouble()
        i += BYTES_PER_SAMPLE
    }
    val count = data.size / BYTES_PER_SAMPLE
    return (sqrt(sumSquares / count) / PCM16_FULL_SCALE).toFloat()
}

/** RMS (0..1) of a little-endian 16-bit-PCM [buffer] from a remote AudioTrackSink.
 *  Reads a duplicate so the source buffer's position is untouched. */
internal fun rms16(buffer: ByteBuffer): Float {
    val shorts = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
    val count = shorts.remaining()
    if (count == 0) return 0f
    var sumSquares = 0.0
    while (shorts.hasRemaining()) {
        val sample = shorts.get().toInt()
        sumSquares += (sample * sample).toDouble()
    }
    return (sqrt(sumSquares / count) / PCM16_FULL_SCALE).toFloat()
}

private const val BYTES_PER_SAMPLE = 2
private const val BYTE_MASK = 0xFF
private const val BYTE_SHIFT = 8
private const val PCM16_FULL_SCALE = 32768.0
