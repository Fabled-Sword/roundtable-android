package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Toggle a reaction on a post or a message. Server: posts/reaction_routes. */
@Serializable
data class ReactionRequest(
    @SerialName("target_type") val targetType: String,
    @SerialName("target_id") val targetId: String,
    val emoji: String,
)

/** Response to a reaction toggle: [reactions] is the target's full updated
 *  summary (authoritative); [reacted] says whether the emoji is now set. */
@Serializable
data class ReactionResult(
    val reacted: Boolean = false,
    val reactions: List<ReactionSummary> = emptyList(),
    // Only on a gold-star toggle: your hand after it.
    @SerialName("gold_stars") val goldStars: GoldStarHand? = null,
)

/** Your gold-star hand (server: posts/gold_stars.py) — how many you can still
 *  give this week, and when the oldest one comes back. */
@Serializable
data class GoldStarHand(
    val enabled: Boolean = false,
    @SerialName("per_week") val perWeek: Int = 0,
    val left: Int = 0,
    @SerialName("next_refill") val nextRefill: String? = null,
)

/** Who put one emoji on one thing, oldest first — the long-press list.
 *
 *  Its own request rather than names on every [ReactionSummary]: a room page
 *  carries fifty messages, and names nobody has asked to see would be paid for
 *  on every load of every timeline in the app. */
@Serializable
data class Reactors(
    val emoji: String = "",
    val users: List<Author> = emptyList(),
)
