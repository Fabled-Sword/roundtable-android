package com.fabledsword.roundtable.soundboard

import android.net.Uri
import com.fabledsword.roundtable.api.SoundboardApi
import com.fabledsword.roundtable.media.MediaRepository
import com.fabledsword.roundtable.models.wire.AddClipRequest
import com.fabledsword.roundtable.models.wire.PlayClipRequest
import com.fabledsword.roundtable.models.wire.SoundClip
import com.fabledsword.roundtable.models.wire.SoundboardPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Boards, and the button that fires one. */
@Singleton
class SoundboardRepository @Inject constructor(
    private val media: MediaRepository,
    retrofit: Retrofit,
) {
    private val api: SoundboardApi = retrofit.create()

    suspend fun boards(): SoundboardPage = api.list()

    /** Upload the audio, then put it on a board. Two steps because they are two
     *  things: the clip is a `MediaAsset` that outlives any board it sits on. */
    suspend fun add(uri: Uri, label: String, board: String): SoundClip {
        val asset = media.upload(uri, kind = AUDIO)
        return api.add(AddClipRequest(mediaAssetId = asset.id, label = label, board = board))
    }

    suspend fun remove(clipId: String) = api.remove(clipId)

    suspend fun play(clipId: String, roomId: String) =
        api.play(clipId, PlayClipRequest(roomId = roomId))

    companion object {
        /** Selects the audio validator server-side rather than leaving the
         *  server to sniff what was sent. */
        const val AUDIO = "audio"
        const val PERSONAL = "personal"
        const val SHARED = "shared"
    }
}
