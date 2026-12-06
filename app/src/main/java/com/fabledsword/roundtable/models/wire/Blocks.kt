package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A member the viewer has chosen not to hear from.
 *
 * The server sends a public profile with `blocked_at` alongside it, so this is
 * [Author]'s fields plus the date — flattened rather than nested because that is
 * the shape on the wire.
 */
@Serializable
data class BlockedMember(
    val id: String,
    @SerialName("display_name") val displayName: String = "",
    val handle: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("blocked_at") val blockedAt: String = "",
)

@Serializable
data class BlockedPage(
    val items: List<BlockedMember> = emptyList(),
)
