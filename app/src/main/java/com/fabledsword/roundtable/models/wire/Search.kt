package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The room a chat search hit belongs to — for context ("in General") + tapping through. */
@Serializable
data class SearchRoomRef(
    val id: String = "",
    val name: String? = null,
    val kind: String? = null,
)

/**
 * A chat-message search hit: a trimmed [ChatMessage] (the extra chat fields are
 * dropped via the Json config's ignoreUnknownKeys) plus the [room] it lives in.
 */
@Serializable
data class SearchMessage(
    val id: String,
    @SerialName("room_id") val roomId: String = "",
    @SerialName("created_at") val createdAt: String = "",
    val author: Author? = null,
    @SerialName("body_html") val bodyHtml: String = "",
    val room: SearchRoomRef = SearchRoomRef(),
    // Set on a reply to a post: the hit opens that post, not the channel.
    @SerialName("thread_post_id") val threadPostId: String? = null,
)

/**
 * GET /api/search?types=… → grouped multi-type results, each bucket capped
 * server-side. [hasMore] flags which buckets have deeper results worth a
 * "See all →" (keyed by bucket name: posts/people/groups/events/messages).
 */
@Serializable
data class SearchResults(
    val posts: List<Post> = emptyList(),
    val people: List<Author> = emptyList(),
    val groups: List<Group> = emptyList(),
    val events: List<EventSummary> = emptyList(),
    val messages: List<SearchMessage> = emptyList(),
    @SerialName("has_more") val hasMore: Map<String, Boolean> = emptyMap(),
)

// GET /api/search?type=<t>&offset=&limit= → one kind, offset-paginated. [total] is
// the full match count (for the "N results" header); [nextOffset] null = last page.
@Serializable
data class PostSearchPage(
    val items: List<Post> = emptyList(),
    @SerialName("next_offset") val nextOffset: Int? = null,
    val total: Int = 0,
)

@Serializable
data class PeopleSearchPage(
    val items: List<Author> = emptyList(),
    @SerialName("next_offset") val nextOffset: Int? = null,
    val total: Int = 0,
)

@Serializable
data class GroupSearchPage(
    val items: List<Group> = emptyList(),
    @SerialName("next_offset") val nextOffset: Int? = null,
    val total: Int = 0,
)

@Serializable
data class EventSearchPage(
    val items: List<EventSummary> = emptyList(),
    @SerialName("next_offset") val nextOffset: Int? = null,
    val total: Int = 0,
)

@Serializable
data class MessageSearchPage(
    val items: List<SearchMessage> = emptyList(),
    @SerialName("next_offset") val nextOffset: Int? = null,
    val total: Int = 0,
)
