package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A post someone with responsibility for its corner of the community vouched
 *  for.
 *
 *  One of exactly two ways into the review surface — the other is a [Burst],
 *  which the engagement job finds on its own. There is deliberately no third:
 *  a member can't elevate their own material, which is what keeps the surface
 *  worth opening.
 */
@Serializable
data class Highlight(
    val id: String,
    val post: Post,
    // Why it's in front of you, in the highlighter's words. Optional.
    val reason: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    // Highlights lapse on a clock rather than waiting to be revoked, so the
    // surface cleans itself.
    @SerialName("expires_at") val expiresAt: String = "",
    // Null when the account is gone — the card falls back to "a moderator"
    // rather than dropping the highlight along with the person.
    @SerialName("highlighted_by") val highlightedBy: Author? = null,
    @SerialName("can_remove") val canRemove: Boolean = false,
)

/** GET /api/highlights → { items }. */
@Serializable
data class HighlightPage(
    val items: List<Highlight> = emptyList(),
)

/** A lively stretch of a room's conversation that the engagement job found on
 *  its own — the machine's guess, where a promotion is a person's judgement.
 *
 *  Nobody has named it yet, which is the point: these are conversations that
 *  are NOT in the stream. [why] is the server's own account of why this one
 *  was ranked for you, shown verbatim — a ranked view that can't say why it
 *  picked something is the thing people distrust about feeds.
 */
@Serializable
data class Burst(
    val id: String,
    @SerialName("room_id") val roomId: String = "",
    @SerialName("room_label") val roomLabel: String = "",
    @SerialName("started_at") val startedAt: String = "",
    @SerialName("ends_at") val endsAt: String? = null,
    // Still going, and still growing.
    val live: Boolean = false,
    @SerialName("message_count") val messageCount: Int = 0,
    val participants: Int = 0,
    @SerialName("anchor_message_id") val anchorMessageId: String? = null,
    val anchor: ChatMessage? = null,
    val preview: List<ChatMessage> = emptyList(),
    val why: String = "",
    @SerialName("can_open") val canOpen: Boolean = false,
)

/** GET /api/bursts/missed → { items }. */
@Serializable
data class BurstPage(
    val items: List<Burst> = emptyList(),
)
