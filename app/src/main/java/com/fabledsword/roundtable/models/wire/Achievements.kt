package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Progress toward the next level: [pct] is 0–100; [atMax] caps the bar. */
@Serializable
data class LevelProgress(
    val level: Int = 1,
    val pct: Int = 0,
    @SerialName("at_max") val atMax: Boolean = false,
)

/** GET /api/users/{id}/achievements — a member's level, streaks, earned badges,
 *  and which badge ids they've pinned for display. */
@Serializable
data class Achievements(
    val level: Int = 1,
    @SerialName("current_streak") val currentStreak: Int = 0,
    @SerialName("longest_streak") val longestStreak: Int = 0,
    val progress: LevelProgress = LevelProgress(),
    val badges: List<Badge> = emptyList(),
    @SerialName("pinned_badge_ids") val pinnedBadgeIds: List<String> = emptyList(),
    /** Your place on every track — sent only when viewing your own profile. */
    val tracks: List<TrackProgress> = emptyList(),
)

/** The next rung of a track: its [tier] number, [name], and the value it needs. */
@Serializable
data class TrackNext(
    val tier: Int = 0,
    val name: String = "",
    val threshold: Double = 0.0,
)

/** One track as its owner sees it: the tier held ([tier] 0 = not started), the
 *  raw [value] in [unit]s, and [next] (null once the top tier is held). */
@Serializable
data class TrackProgress(
    val track: String,
    val name: String = "",
    val icon: String = "",
    val color: String = "#4A5D7E",
    val unit: String = "",
    val tier: Int = 0,
    @SerialName("tier_count") val tierCount: Int = 0,
    @SerialName("tier_name") val tierName: String? = null,
    val value: Double = 0.0,
    val next: TrackNext? = null,
    val pct: Int = 0,
)

/** PATCH /api/badges/pins body — the badges (≤3) to pin for display. */
@Serializable
data class PinsRequest(
    @SerialName("badge_ids") val badgeIds: List<String>,
)

/** PATCH /api/badges/pins response — the validated, stored pin set. */
@Serializable
data class PinsResult(
    val pinned: List<String> = emptyList(),
)
