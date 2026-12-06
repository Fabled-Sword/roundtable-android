package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.Serializable

/** A processed image returned by POST /api/media/upload. [renditions] maps a
 *  pixel-width label to a "/media/…" path; [id] is referenced as an image node's
 *  `mediaId` in body_json. Server: models/media_asset.MediaAsset.to_dict. */
@Serializable
data class MediaAsset(
    val id: String,
    val width: Int = 0,
    val height: Int = 0,
    val renditions: Map<String, String> = emptyMap(),
)
