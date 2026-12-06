package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One clip on a board. Server: models/soundboard.SoundboardClip.
 *
 * [url] is the stored audio under `/media/`, which is public — carried on the
 * clip so a board is one request rather than one per button.
 */
@Serializable
data class SoundClip(
    val id: String,
    val label: String = "",
    val board: String = "personal",
    val ordinal: Int = 0,
    val url: String? = null,
    @SerialName("duration_ms") val durationMs: Int? = null,
)

/**
 * Both boards in one response, because the panel shows them as tabs and a tab
 * switch should not wait on the network.
 *
 * [canCurate] is the server's answer, not a guess: it decides whether the shared
 * tab offers an add control at all, rather than offering one that 403s.
 */
@Serializable
data class SoundboardPage(
    val personal: List<SoundClip> = emptyList(),
    val shared: List<SoundClip> = emptyList(),
    @SerialName("can_curate") val canCurate: Boolean = false,
)

/** Body of POST /api/soundboard. */
@Serializable
data class AddClipRequest(
    @SerialName("media_asset_id") val mediaAssetId: String,
    val label: String,
    val board: String,
)

/** Body of POST /api/soundboard/<id>/play. */
@Serializable
data class PlayClipRequest(@SerialName("room_id") val roomId: String)
