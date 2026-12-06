package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The conversation the server proposes around a tapped message, as the ids of
 *  its messages, oldest first. The tapped message is a pivot into its
 *  conversation, so earlier messages are routinely included.
 */
@Serializable
data class PromotionSuggestion(
    @SerialName("message_ids") val messageIds: List<String> = emptyList(),
    @SerialName("anchor_message_id") val anchorMessageId: String? = null,
    @SerialName("message_count") val messageCount: Int = 0,
    val participants: Int = 0,
    // The most talked-about of those messages, when there is one. Seeds the
    // title — usually the closest thing to a headline the conversation produced
    // on its own.
    val anchor: ChatMessage? = null,
    // What the promoter picks from, oldest first: the suggested messages and a
    // few of the channel's on either side. [messageIds] start out chosen.
    val messages: List<ChatMessage> = emptyList(),
)

/** POST /api/promotions body.
 *
 *  There is no body field: the title IS the body, wrapped server-side into a
 *  one-paragraph doc. The substance is the promoted messages, fixed from then
 *  on and read live, so an edit in the room shows on the post.
 */
@Serializable
data class CreatePromotionRequest(
    val title: String,
    @SerialName("room_id") val roomId: String,
    @SerialName("message_ids") val messageIds: List<String>,
    val tags: List<String> = emptyList(),
    // Reaches the whole community past membership and mute. The server requires
    // BOTH a group-owned room and the moderate_content capability.
    @SerialName("is_announcement") val isAnnouncement: Boolean = false,
)

/** PATCH /api/promotions/{id} body — the title is the only editable part.
 *  Omitting [tags] leaves the labels alone. */
@Serializable
data class RetitlePromotionRequest(
    val title: String,
    val tags: List<String>? = null,
)
