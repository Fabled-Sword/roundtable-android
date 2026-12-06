package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A snapshot of the message a chat message replies to. Degrades to
 *  {author:null, deleted:true} when the parent was since removed. */
@Serializable
data class ReplyStub(
    val id: String,
    val author: Author? = null,
    val excerpt: String = "",
    val deleted: Boolean = false,
)

/** A chat message. The wire form carries rendered [bodyHtml] (no source doc);
 *  [removed] is the soft-deleted state. */
@Serializable
data class ChatMessage(
    val id: String,
    // The sender's own id, echoed by the server. Present only on messages this
    // device sent (and only since the app started minting them), which is what
    // lets an arriving message be matched against the copy already held on disk
    // instead of appearing beside it.
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("room_id") val roomId: String = "",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("reply_to") val replyTo: ReplyStub? = null,
    val pinned: Boolean = false,
    @SerialName("pin_pending") val pinPending: Boolean = false,
    @SerialName("pin_starts_at") val pinStartsAt: String? = null,
    @SerialName("pin_expires_at") val pinExpiresAt: String? = null,
    val author: Author? = null,
    @SerialName("body_html") val bodyHtml: String = "",
    // The stored document behind the HTML. Needed to EDIT a message without
    // destroying it: the HTML keeps a file's id but only an image's src, and a
    // mention's handle rather than its user id, so a body rebuilt from it is a
    // guess. Null on a tombstone, and on anything this viewer may not read.
    @SerialName("body_json") val bodyJson: JsonObject? = null,
    val reactions: List<ReactionSummary> = emptyList(),
    val edited: Boolean = false,
    val removed: Boolean = false,
    @SerialName("removed_at") val removedAt: String? = null,
    @SerialName("removed_by") val removedBy: Author? = null,
    // A poll asked in this channel, or null. Asking pins the message, and
    // [PollSummary.youVoted] is what folds that pin away once you've answered.
    val poll: PollSummary? = null,
    // How many live replies quote this message. The replies themselves stay in
    // the timeline where they were said — this only says there is a thread worth
    // gathering, so the row can offer to.
    @SerialName("reply_count") val replyCount: Int = 0,
    // Set on a reply to a promoted post: it belongs to that post, not to the
    // channel's timeline.
    @SerialName("thread_post_id") val threadPostId: String? = null,
    // The posts this message was promoted into, oldest first. The channel marks
    // it and links to the post, which is where its replies are.
    @SerialName("promoted_in") val promotedIn: List<PromotedIn> = emptyList(),
    // The viewer blocked this author, so the server sent a tombstone: no body,
    // no name, no reactions. A tombstone rather than a gap keeps the replies
    // around it readable. Per viewer — the author's own copy is untouched.
    val blocked: Boolean = false,
)

/** A chat room. [kind] is "dm" | "standing"; [name] is null for DMs (the title is
 *  derived from the other members). Membership fields (pinned/notify_level/role) are the
 *  viewer's own. */
@Serializable
data class ChatRoom(
    val id: String,
    val kind: String = "standing",
    val name: String? = null,
    @SerialName("auto_join") val autoJoin: Boolean = false,
    // The space this channel belongs to; null = main space (community
    // standing rooms and DMs). groupName rides along because several
    // spaces will each have a `general`, so the name alone is ambiguous.
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    // The space's picture, so the list can head its section with the space's own
    // identity rather than a line of small text.
    @SerialName("group_avatar_path") val groupAvatarPath: String? = null,
    val members: List<Author> = emptyList(),
    @SerialName("last_message") val lastMessage: ChatMessage? = null,
    @SerialName("unread_count") val unreadCount: Int = 0,
    // Of those, how many named you. Separate from unreadCount because the list
    // asks two questions of a room — is anything happening here, and is any of
    // it for me — and one number could only ever answer the first.
    @SerialName("mention_count") val mentionCount: Int = 0,
    // Where this member stopped reading — the anchor for the "New" line. Rides
    // the room LIST because opening a room marks it read, so the room's own
    // load can only ever answer "just now".
    @SerialName("last_read_at") val lastReadAt: String? = null,
    @SerialName("updated_at") val updatedAt: String = "",
    // Where this channel sits in its space's list, for everybody — an admin's
    // arrangement, not a personal one (pinOrder is the personal one). Defaulted
    // rather than nullable: a server that predates the column answers without
    // the field, and every room sorting equal then falls through to the next
    // comparator instead of crashing. 0 on a DM, which has no fixed home.
    val position: Int = 0,
    val pinned: Boolean = false,
    @SerialName("pin_order") val pinOrder: Int? = null,
    // How much this room may interrupt you: all | mentions | none. Replaced a
    // `muted` boolean, which was the choice between drowning and going deaf.
    // Defaulted here as well as on the server so a room from an older payload
    // reads as the ordinary setting rather than as silence. The literal rather
    // than chat.NotifyLevel.MENTIONS on purpose: these wire types are the
    // transport and depend on nothing, and `chat` already depends on them.
    @SerialName("notify_level") val notifyLevel: String = "mentions",
    val role: String = "member",
)

/** GET /api/chat/rooms response. */
@Serializable
data class RoomsPage(val items: List<ChatRoom> = emptyList())

/** GET /api/chat/rooms/alerts: the unread conversations the phone's shade shows. */
@Serializable
data class ConversationAlertsPage(val items: List<ConversationAlert> = emptyList())

/** One conversation worth a notification: the room, how many messages are
 *  waiting, and the newest few of them, oldest first. */
@Serializable
data class ConversationAlert(
    val room: ChatRoom,
    val unread: Int = 0,
    val messages: List<ChatMessage> = emptyList(),
)

/** An unpaginated `{items}` list of messages — the pinned rail and a message's
 *  gathered replies both come back this way. */
@Serializable
data class MessageList(val items: List<ChatMessage> = emptyList())

/** One post a channel message was promoted into, and how many replies it has. */
@Serializable
data class PromotedIn(
    @SerialName("post_id") val postId: String,
    @SerialName("reply_count") val replyCount: Int = 0,
)

/** GET /api/chat/rooms/{id}/messages response — newest-first, keyset-paginated. */
@Serializable
data class MessagesPage(
    val items: List<ChatMessage> = emptyList(),
    @SerialName("next_cursor") val nextCursor: String? = null,
    // Anchored fetches only (`until`): whether the named message is in this
    // page. False means it is further back than one jump reads.
    val reached: Boolean = false,
)

/** A poll to ask alongside a message.
 *
 *  [closesAt] is required: asking pins the message, and a pin with no clock
 *  never lets go. Omitting it returns `poll_closes_at_required`.
 *
 *  [options] are plain strings ("which one") or dated objects ("which day"),
 *  and never a mix. A closed poll of dates can become a calendar event. Build
 *  them with [plainPollOptions] or [datedPollOptions].
 */
@Serializable
data class PollDraft(
    val options: JsonArray,
    @SerialName("closes_at") val closesAt: String,
    @SerialName("multiple_choice") val multipleChoice: Boolean = false,
)

/** One candidate date: [startsAt] is an ISO instant, UTC midnight when
 *  [allDay]. [note] is optional, since the date is the label. */
data class PollDateChoice(val startsAt: String, val allDay: Boolean, val note: String)

fun plainPollOptions(options: List<String>): JsonArray =
    buildJsonArray { options.forEach { add(it) } }

fun datedPollOptions(options: List<PollDateChoice>): JsonArray =
    buildJsonArray {
        options.forEach { choice ->
            add(
                buildJsonObject {
                    put("text", choice.note)
                    put("starts_at", choice.startsAt)
                    put("all_day", choice.allDay)
                },
            )
        }
    }

/** POST /api/chat/rooms/{id}/messages body. [bodyJson] is a TipTap doc (built with
 *  util.composeBodyJson); [replyToId] targets a message to reply to; [poll] asks
 *  a question, which pins the message until its answer has been up a while. */
@Serializable
data class SendMessageRequest(
    @SerialName("body_json") val bodyJson: JsonObject,
    @SerialName("reply_to_id") val replyToId: String? = null,
    val poll: PollDraft? = null,
    // This device's own id for the message. It makes the send idempotent, which
    // is what lets a retry after a timeout be safe: the server returns the
    // message the first attempt created rather than posting a second one.
    @SerialName("client_id") val clientId: String? = null,
    // Makes this a reply on a post promoted from the room, not a message in the
    // channel. The server checks the post came from this room.
    @SerialName("thread_post_id") val threadPostId: String? = null,
)

/** PUT /api/chat/messages/{id} body — the edited TipTap doc. */
@Serializable
data class EditMessageRequest(
    @SerialName("body_json") val bodyJson: JsonObject,
)

/** POST /api/chat/messages/{id}/pin body. [pinned] toggles the pin; the app pins
 *  indefinitely (no scheduled window). */
@Serializable
data class PinMessageRequest(
    val pinned: Boolean,
)

/** POST /api/chat/rooms body — create a DM ([kind]="dm" + [userId], find-or-create)
 *  or a standing room ([kind]="standing" + [name] + [memberIds]). Null fields are
 *  omitted by the Json config. */
@Serializable
data class CreateRoomRequest(
    val kind: String,
    @SerialName("user_id") val userId: String? = null,
    val name: String? = null,
    @SerialName("member_ids") val memberIds: List<String>? = null,
)

/** POST /api/chat/rooms/{id}/mute body. */
@Serializable
data class NotifyLevelRequest(
    val level: String,
)

/** POST /api/chat/rooms/{id}/pin body (pins the room in the viewer's list). */
@Serializable
data class RoomPinRequest(
    val pinned: Boolean,
)

/** POST /api/chat/rooms/pins/reorder body — the viewer's pinned rooms, in order. */
@Serializable
data class ReorderPinsRequest(
    @SerialName("ordered_ids") val orderedIds: List<String>,
)

/** GET /api/chat/rooms/{id}/receipts response: other members' read-up-to markers
 *  (self excluded), keyed by user id with an ISO last-read timestamp. Seeds the
 *  "Seen" label; live `read` events keep it fresh. */
@Serializable
data class ReceiptsResponse(
    val receipts: Map<String, String> = emptyMap(),
)

/** POST /api/chat/rooms/read response: how many conversations actually went
 *  quiet. Not the number of rooms you are in — a room nobody had spoken in was
 *  never unread, so clearing it is not news worth reporting back. */
@Serializable
data class MarkAllReadResponse(
    val rooms: Int = 0,
)

/** The space a shared channel belongs to. Nested rather than the room list's
 *  flat group_id/group_name pair: a row drawing this asks one question — which
 *  space, if any — and two parallel nullable fields are two chances to
 *  disagree. */
@Serializable
data class RoomSpace(
    val id: String = "",
    val name: String? = null,
)

/** One channel a viewer and a member are both in. */
@Serializable
data class SharedRoom(
    val id: String = "",
    val kind: String = "standing",
    val name: String? = null,
    val group: RoomSpace? = null,
)

/** GET /api/users/{id}/shared-rooms → { items, total }.
 *
 *  [total] is the true count and [items] is capped, so a member you share
 *  thirty channels with reads "and 22 more" rather than filling the screen. */
@Serializable
data class SharedRoomsPage(
    val items: List<SharedRoom> = emptyList(),
    val total: Int = 0,
)
