package com.fabledsword.roundtable.soundboard

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.fabledsword.roundtable.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays a clip somebody fired.
 *
 * `MediaPlayer` rather than a WebRTC track, and not because it is easier: voice
 * is a P2P mesh with no server in the media path, so a fired clip was never
 * going to travel as call audio. Playing it here also keeps it away from the
 * call's echo cancellation, which would otherwise have a fair claim that a clip
 * coming out of the speaker is echo, and duck it.
 *
 * No ExoPlayer dependency for a 30-second sting.
 */
@Singleton
class ClipPlayer @Inject constructor(
    @ApplicationScope private val scope: CoroutineScope,
) {

    private val playing = mutableSetOf<MediaPlayer>()

    /**
     * Failure is silent on purpose. A sound that doesn't arrive is a missed
     * joke; a dialog about a missed joke is worse than the thing it reports.
     *
     * [onDone] fires exactly once when this clip is over — finished, failed, or
     * never really started — so a caller can show something for precisely as
     * long as the sound exists.
     */
    @Synchronized
    fun play(url: String?, onDone: () -> Unit = {}) {
        if (url == null || playing.size >= MAX_CONCURRENT) {
            onDone()
            return
        }
        val started = runCatching {
            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    // VOICE_COMMUNICATION so it follows the call's routing —
                    // a clip out of the earpiece while the call is on speaker
                    // would be the one thing nobody could explain.
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            player.setDataSource(url)
            player.setOnCompletionListener { release(it, onDone) }
            player.setOnErrorListener { mp, _, _ ->
                release(mp, onDone)
                true
            }
            player.setOnPreparedListener(MediaPlayer::start)
            player.prepareAsync()
            playing.add(player)
            // A download that stalls after the connection opens fires neither
            // completion nor error, and would hold this slot forever — three of
            // those and the board is silently mute until process death. Clips
            // are 30s-capped, so past this deadline the slot is reclaimable.
            scope.launch(Dispatchers.Main) {
                delay(STALL_DEADLINE_MS)
                release(player, onDone)
            }
        }.isSuccess
        if (!started) onDone()
    }

    @Synchronized
    private fun release(player: MediaPlayer, onDone: () -> Unit) {
        // Already released (the deadline racing normal completion) — the first
        // path through owns the slot and the callback.
        if (!playing.remove(player)) return
        runCatching { player.release() }
        onDone()
    }

    private companion object {
        /** Two people firing at once should both be heard; twenty should not be
         *  able to bury the conversation. */
        const val MAX_CONCURRENT = 3

        /** Clip cap (30s) plus slack for the download itself. */
        const val STALL_DEADLINE_MS = 35_000L
    }
}
