package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** An earned/earnable badge. [icon] is an emoji glyph; [color] a hex string.
 *  [awardedAt] is present only in the achievements payload (earned badges).
 *  A built-in badge can be one rung of a [track] — one thing measured over
 *  time, with [tierCount] tiers; the server already collapses a track to the
 *  highest [tier] held, so a member's list shows it once. */
@Serializable
data class Badge(
    val id: String,
    val key: String = "",
    val name: String = "",
    val description: String = "",
    val icon: String = "🏅",
    val color: String = "#4A5D7E",
    val category: String = "",
    @SerialName("is_auto") val isAuto: Boolean = false,
    @SerialName("awarded_at") val awardedAt: String? = null,
    val track: String? = null,
    val tier: Int? = null,
    @SerialName("tier_count") val tierCount: Int? = null,
)

/** A role, rendered as a colored badge/chip. Higher [position] = more primary. */
@Serializable
data class Role(
    val id: String,
    val name: String = "",
    val color: String = "#4A5D7E",
    val position: Int = 0,
)

/** GET /api/roles/badges — the role registry + per-user role assignments. */
@Serializable
data class RolesBadges(
    val roles: List<Role> = emptyList(),
    val assignments: Map<String, List<String>> = emptyMap(),
)

/** GET /api/badges/display — the displayed badges (by id) + each user's ≤3
 *  display-badge ids (pinned, or a 3-most-recent fallback). */
@Serializable
data class DisplayBadges(
    val badges: Map<String, Badge> = emptyMap(),
    val displays: Map<String, List<String>> = emptyMap(),
)
