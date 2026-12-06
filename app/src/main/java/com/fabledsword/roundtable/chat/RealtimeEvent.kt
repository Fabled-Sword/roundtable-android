package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A decoded inbound chat WebSocket frame. Only the chat events the client acts on
 *  are modelled; presence/voice/feed frames parse to null and are ignored. Every
 *  event names the [roomId] it targets so a listener can filter in one place. */
sealed interface RealtimeEvent {
    val roomId: String

    data class MessageNew(override val roomId: String, val message: ChatMessage) : RealtimeEvent

    data class MessageEdited(override val roomId: String, val message: ChatMessage) : RealtimeEvent

    data class MessageDeleted(override val roomId: String, val messageId: String) : RealtimeEvent

    data class Typing(override val roomId: String, val userId: String) : RealtimeEvent

    data class ReadReceipt(
        override val roomId: String,
        val userId: String,
        val lastReadAt: String,
    ) : RealtimeEvent

    data class MessagePinned(override val roomId: String, val message: ChatMessage) : RealtimeEvent

    data class MessageUnpinned(override val roomId: String, val messageId: String) : RealtimeEvent

    /**
     * The room changed in a way too large to ride the socket (pg_notify caps a
     * payload at 8KB; a message body can be 50KB), so the server sent this nudge
     * instead of the change. The answer is a refetch, never a patch — there is
     * nothing in the frame to patch from.
     */
    data class RoomRefresh(override val roomId: String) : RealtimeEvent

    /**
     * Somebody in the call tapped a soundboard clip.
     *
     * Unlike a notification frame this one does name a room, so it belongs here.
     * It carries the audio's URL because there is no server in the voice media
     * path — the frame IS the delivery, and a round trip before the punchline
     * would be the wrong kind of comic timing.
     */
    data class Soundboard(
        override val roomId: String,
        val clipId: String,
        val label: String,
        val url: String?,
        val by: String?,
    ) : RealtimeEvent

    /**
     * Something happened to a post promoted from this room. Replies to a post
     * are messages of the room but never part of its channel, so these are
     * their own frames: a channel only updates the "Promoted" chip on the
     * messages the post holds, and the post's own screen updates its replies.
     */
    sealed interface PostThread : RealtimeEvent {
        val postId: String
    }

    /** A reply was sent or edited. [replyCount] is the post's count after a
     *  send, and null for an edit. */
    data class PostReply(
        override val roomId: String,
        override val postId: String,
        val message: ChatMessage,
        val replyCount: Int?,
    ) : PostThread

    data class PostReplyDeleted(
        override val roomId: String,
        override val postId: String,
        val messageId: String,
        val replyCount: Int,
    ) : PostThread

    /** Messages of this room became a post, or a post made from them was
     *  taken down ([live] false) or put back. A post put back carries the
     *  replies it already has. */
    data class MessagesPromoted(
        override val roomId: String,
        override val postId: String,
        val messageIds: List<String>,
        val live: Boolean = true,
        val replyCount: Int = 0,
    ) : PostThread
}

/** Decode a raw WS frame into a [RealtimeEvent], or null for frames we ignore or
 *  can't parse. */
fun parseRealtimeEvent(json: Json, raw: String): RealtimeEvent? {
    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    return when (obj.str("type")) {
        "message" -> messageEvent(json, obj, edited = false)
        "message_edited" -> messageEvent(json, obj, edited = true)
        "message_deleted" -> deletedEvent(obj)
        "typing" -> typingEvent(obj)
        "read" -> readEvent(obj)
        "message_pinned" -> pinnedEvent(json, obj)
        "message_unpinned" -> unpinnedEvent(obj)
        "room_refresh" -> obj.str("room_id")?.let { RealtimeEvent.RoomRefresh(it) }
        "soundboard" -> soundboardEvent(obj)
        "post_reply", "post_reply_deleted", "messages_promoted", "messages_unpromoted" ->
            postThreadEvent(json, obj)
        else -> null
    }
}

private fun messageEvent(json: Json, obj: JsonObject, edited: Boolean): RealtimeEvent? {
    val message = obj["message"]
        ?.let { runCatching { json.decodeFromJsonElement(ChatMessage.serializer(), it) }.getOrNull() }
        ?: return null
    return if (edited) {
        RealtimeEvent.MessageEdited(message.roomId, message)
    } else {
        RealtimeEvent.MessageNew(message.roomId, message)
    }
}

private fun deletedEvent(obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val id = obj.str("message_id")
    return if (room != null && id != null) RealtimeEvent.MessageDeleted(room, id) else null
}

private fun pinnedEvent(json: Json, obj: JsonObject): RealtimeEvent? {
    val message = obj["message"]
        ?.let { runCatching { json.decodeFromJsonElement(ChatMessage.serializer(), it) }.getOrNull() }
        ?: return null
    return RealtimeEvent.MessagePinned(message.roomId, message)
}

private fun unpinnedEvent(obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val id = obj.str("message_id")
    return if (room != null && id != null) RealtimeEvent.MessageUnpinned(room, id) else null
}

private fun soundboardEvent(obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val clip = obj.str("clip_id")
    return if (room != null && clip != null) {
        RealtimeEvent.Soundboard(
            roomId = room,
            clipId = clip,
            label = obj.str("label").orEmpty(),
            url = obj.str("url"),
            by = obj.str("by"),
        )
    } else {
        null
    }
}

private fun postThreadEvent(json: Json, obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val post = obj.str("post_id")
    if (room == null || post == null) return null
    val count = obj["reply_count"]?.jsonPrimitive?.intOrNull
    return when (obj.str("type")) {
        "post_reply" -> obj["message"]
            ?.let { runCatching { json.decodeFromJsonElement(ChatMessage.serializer(), it) }.getOrNull() }
            ?.let { RealtimeEvent.PostReply(room, post, it, count) }
        "post_reply_deleted" -> obj.str("message_id")
            ?.let { RealtimeEvent.PostReplyDeleted(room, post, it, count ?: 0) }
        else -> obj["message_ids"]
            ?.let { ids -> runCatching { ids.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }.getOrNull() }
            ?.let {
                RealtimeEvent.MessagesPromoted(room, post, it, obj.str("type") != "messages_unpromoted", count ?: 0)
            }
    }
}

private fun typingEvent(obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val user = obj.str("user_id")
    return if (room != null && user != null) RealtimeEvent.Typing(room, user) else null
}

private fun readEvent(obj: JsonObject): RealtimeEvent? {
    val room = obj.str("room_id")
    val user = obj.str("user_id")
    val at = obj.str("last_read_at")
    return if (room != null && user != null && at != null) RealtimeEvent.ReadReceipt(room, user, at) else null
}

private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
