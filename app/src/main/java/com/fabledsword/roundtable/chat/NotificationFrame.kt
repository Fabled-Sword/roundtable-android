package com.fabledsword.roundtable.chat

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * "Something concerns you — go and look." Carries nothing else, on purpose.
 *
 * A frame with its own text would have to be de-duplicated against the catch-up
 * read that runs on every reconnect, and it has no id to compare with: a drop
 * moments after a live frame would announce the same thing twice. Contentless
 * means one code path for "a frame arrived" and "we just reconnected", because
 * they mean the same thing.
 *
 * Deliberately NOT a [RealtimeEvent]: every variant of that interface names a
 * `roomId`, and a badge award belongs to no room.
 *
 * Server: notifications/emit.py.
 */
object NotificationFrame

/** Recognise a `notification` frame, or null for anything else on the socket. */
fun parseNotificationFrame(json: Json, raw: String): NotificationFrame? =
    frameOfType(json, raw, "notification", NotificationFrame)

/**
 * "Your unread conversations may have changed — read the list again." Sent when
 * a message arrives that may interrupt you, and when your read marker moves on
 * another device. Contentless for the same reason as [NotificationFrame]: the
 * list read is the one copy, so a frame and a reconnect take one path.
 *
 * Server: chat/alerts.py.
 */
object ConversationsFrame

fun parseConversationsFrame(json: Json, raw: String): ConversationsFrame? =
    frameOfType(json, raw, "conversations", ConversationsFrame)

/** [frame] when [raw] is a frame of [type], else null. The whole body is inside
 *  `runCatching`, not just the parse: `jsonPrimitive` throws on a non-primitive,
 *  and this runs in OkHttp's listener inside a background service, where a throw
 *  would take the socket down and stop every notification over one bad frame. */
private fun <T> frameOfType(json: Json, raw: String, type: String, frame: T): T? = runCatching {
    val obj = json.parseToJsonElement(raw).jsonObject
    frame.takeIf { obj["type"]?.jsonPrimitive?.contentOrNull == type }
}.getOrNull()
