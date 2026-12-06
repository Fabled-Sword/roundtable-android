package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Public author shape carried on feed posts (server User.to_public_dict). */
@Serializable
data class Author(
    val id: String,
    @SerialName("display_name") val displayName: String = "",
    val handle: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    val bio: String? = null,
    @SerialName("status_text") val statusText: String? = null,
)

/** A tag and how many promotions carry it — the composer's autocomplete and the
 *  discovery rail read the same shape. The count is what ranks them, so the more
 *  used a label is the sooner it is offered, which is how a shared vocabulary
 *  converges instead of forking. */
@Serializable
data class TagSuggestion(
    val label: String,
    val count: Int = 0,
)

/** GET /api/tags → { items }. */
@Serializable
data class TagSuggestionPage(val items: List<TagSuggestion> = emptyList())

/** Compact group attribution for a surfaced group post / announcement. */
@Serializable
data class PostGroup(
    val id: String,
    val name: String,
    val visibility: String = "public",
)

@Serializable
data class ReactionSummary(
    val emoji: String,
    val count: Int = 0,
    val you: Boolean = false,
)

@Serializable
data class PollOptionSummary(
    val id: String,
    val text: String,
    val votes: Int = 0,
    val voted: Boolean = false,
    // Set on a SCHEDULING poll, where each option is a candidate date and the
    // winner can become a calendar event. Null on a plain "which one" poll.
    @SerialName("starts_at") val startsAt: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
)

/** A poll asked in a channel, hanging off the message that asked it. */
@Serializable
data class PollSummary(
    val id: String,
    @SerialName("multiple_choice") val multipleChoice: Boolean = false,
    // Two clocks: [closesAt] ends the voting, [closedAt] is set when someone
    // closed it early. [isClosed] is the server's verdict on both.
    @SerialName("is_closed") val isClosed: Boolean = false,
    @SerialName("closes_at") val closesAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("total_voters") val totalVoters: Int = 0,
    // Whether THIS viewer has answered. Derived server-side from their votes,
    // never stored — it is what folds a pinned poll away for someone who has
    // already answered, and a stored dismissal flag would keep it folded after
    // they retracted their vote.
    @SerialName("you_voted") val youVoted: Boolean = false,
    // Read off the options rather than a stored flag, so it can't be wrong.
    @SerialName("is_scheduling") val isScheduling: Boolean = false,
    // The calendar event this poll produced, once someone has promoted it.
    @SerialName("event_id") val eventId: String? = null,
    val options: List<PollOptionSummary> = emptyList(),
)

/** One post as served by the feed / post-detail endpoints (serialize_post).
 *
 *  A post is not written; it is a chat message someone promoted. [promotion] is
 *  therefore present on every post — a null there means the row is broken, not
 *  that this is some other kind of post.
 */
@Serializable
data class Post(
    val id: String,
    val author: Author? = null,
    val group: PostGroup? = null,
    @SerialName("is_announcement") val isAnnouncement: Boolean = false,
    @SerialName("body_html") val bodyHtml: String = "",
    // Canonical TipTap doc for the title. Only rendered content declares fields;
    // ignored keys drop.
    @SerialName("body_json") val bodyJson: JsonObject? = null,
    val tags: List<String> = emptyList(),
    val reactions: List<ReactionSummary> = emptyList(),
    val edited: Boolean = false,
    // Soft-deleted. The feed still returns your OWN removed posts (server:
    // `deleted_at IS NULL OR author_id = you`), so this is not a "will never
    // arrive" flag — a card that ignores it shows a deleted post as a live one.
    val removed: Boolean = false,
    @SerialName("removed_at") val removedAt: String? = null,
    // Who took it down. Load-bearing beyond the label: an author may restore
    // only what they removed themselves, so `removedBy.id == author.id` is how
    // the client knows whether to offer Restore at all.
    @SerialName("removed_by") val removedBy: Author? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("last_activity_at") val lastActivityAt: String = "",
    // The stretch of room conversation this names. Its body is only the TITLE —
    // the substance is the live transcript in here, read from the source room
    // rather than copied.
    val promotion: PromotionBlock? = null,
    // Which channel it landed from.
    val origin: PostOrigin? = null,
) {
    val isPromotion: Boolean get() = promotion != null
}

/** The provenance axis of a stream card: which channel it came from. */
@Serializable
data class PostOrigin(
    @SerialName("room_id") val roomId: String = "",
    val label: String = "",
)

/** The messages a post was promoted from, as they ride on it.
 *
 *  Deliberately a LENS, not a copy: [anchor] and [preview] are read live from
 *  the source room, so edits and deletions there are reflected here. Which
 *  messages it holds ([messageIds]) was fixed when it was promoted.
 */
@Serializable
data class PromotionBlock(
    @SerialName("room_id") val roomId: String = "",
    @SerialName("room_label") val roomLabel: String = "",
    @SerialName("message_ids") val messageIds: List<String> = emptyList(),
    @SerialName("message_count") val messageCount: Int = 0,
    val participants: Int = 0,
    @SerialName("anchor_message_id") val anchorMessageId: String? = null,
    val anchor: ChatMessage? = null,
    val preview: List<ChatMessage> = emptyList(),
    // Whether the viewer is in the source room and can open it.
    @SerialName("can_open") val canOpen: Boolean = false,
    // Replies live on the post. The card carries the newest few, oldest first;
    // the post's own page reads them all.
    @SerialName("reply_count") val replyCount: Int = 0,
    val replies: List<ChatMessage> = emptyList(),
    // Answering is for members of the room the post was promoted from.
    @SerialName("can_reply") val canReply: Boolean = false,
)

/** GET /api/posts/{id}/replies: a post's replies, oldest first, paged. */
@Serializable
data class RepliesPage(
    val items: List<ChatMessage> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

/** A keyset-paginated page of the feed; [nextCursor] is null at the end. */
@Serializable
data class FeedPage(
    val items: List<Post> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)
