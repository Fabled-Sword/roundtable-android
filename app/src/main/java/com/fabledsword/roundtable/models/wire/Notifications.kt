package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One notification (server notifications/routes._serialize). [link] is a web
 *  path (e.g. /posts/{id}); the app deep-links from it. A link may carry a
 *  #fragment; the target regexes stop at the '#', so it still resolves to the
 *  post. */
@Serializable
data class NotificationItem(
    val id: String,
    val kind: String = "",
    val actor: Author? = null,
    @SerialName("source_type") val sourceType: String = "",
    @SerialName("source_id") val sourceId: String = "",
    val link: String? = null,
    // The noun the phrase leaves out, resolved by the server at read time:
    // which badge, which level, which role and what it opened, which room.
    // Present only on the kinds that need one.
    val context: NotificationContext? = null,
    val read: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
)

/** What `context` can hold (server notifications/routes._context). Every field
 *  is optional because each kind fills only its own. */
@Serializable
data class NotificationContext(
    // role_granted / role_revoked. Null when the role has since been deleted.
    val role: NotificationRole? = null,
    // The channels that role opens, as of now.
    val rooms: List<NotificationRoom> = emptyList(),
    // room_added.
    val room: NotificationRoom? = null,
    // achievement. Absent when the badge has since been deleted.
    val badge: NotificationBadge? = null,
    // level_up: the level the member holds NOW, not necessarily the one this
    // notification was sent for, since nothing records that number.
    val level: Int? = null,
    // pledge_granted / pledge_lapsed for a space. Absent when it has since been deleted.
    val space: NotificationSpace? = null,
)

@Serializable
data class NotificationSpace(val id: String = "", val name: String = "")

@Serializable
data class NotificationRole(val name: String = "", val color: String = "")

@Serializable
data class NotificationRoom(val id: String = "", val name: String? = null)

@Serializable
data class NotificationBadge(val name: String = "", val icon: String = "", val description: String = "")

/** A keyset-paginated page of notifications. */
@Serializable
data class NotificationPage(
    val items: List<NotificationItem> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
)

/** POST /api/notifications/read body. Null ids = mark all read. */
@Serializable
data class MarkReadRequest(
    val ids: List<String>? = null,
)

/** GET /api/notifications/unread_count response. */
@Serializable
data class UnreadCount(
    val count: Int = 0,
)
