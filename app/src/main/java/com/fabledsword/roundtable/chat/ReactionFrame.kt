package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ReactionSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One emoji's tally on a target, as the server counted it. */
data class ReactionCount(val emoji: String, val count: Int)

/**
 * Somebody reacted to a message or a post.
 *
 * Deliberately NOT a [RealtimeEvent], for the same reason [NotificationFrame]
 * isn't: every variant of that interface names a `roomId`, and a reaction on a
 * post belongs to no room. Message reactions do carry one, but splitting the
 * frame across two channels by its target type would mean two parsers and two
 * apply paths for one server event.
 *
 * [counts] carries no `you`, and that is the point: the frame is one payload
 * sent to a whole room, and `you` is a different answer for every recipient.
 * [userId] plus [reacted] is what each client needs to work out its own — see
 * [applyReactionFrame].
 */
data class ReactionUpdate(
    val targetType: String,
    val targetId: String,
    val emoji: String,
    val userId: String,
    val reacted: Boolean,
    val counts: List<ReactionCount>,
)

/** Recognise a `reaction` frame, or null for anything else on the socket.
 *
 *  Wrapped whole in `runCatching` for the reason [parseNotificationFrame] is:
 *  the accessors throw on a shape they don't expect, and this runs in OkHttp's
 *  listener — a throw there takes the socket down. */
fun parseReactionFrame(json: Json, raw: String): ReactionUpdate? {
    return runCatching {
        val obj = json.parseToJsonElement(raw).jsonObject
        if (obj["type"]?.jsonPrimitive?.contentOrNull != "reaction") return@runCatching null
        val counts = obj["reactions"]?.jsonArray.orEmpty().mapNotNull { el ->
            val row = el.jsonObject
            val emoji = row["emoji"]?.jsonPrimitive?.contentOrNull
            val count = row["count"]?.jsonPrimitive?.intOrNull
            if (emoji != null && count != null) ReactionCount(emoji, count) else null
        }
        ReactionUpdate(
            targetType = obj["target_type"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null,
            targetId = obj["target_id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null,
            emoji = obj["emoji"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            userId = obj["user_id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            reacted = obj["reacted"]?.jsonPrimitive?.booleanOrNull ?: false,
            counts = counts,
        )
    }.getOrNull()
}

/**
 * Fold a live reaction frame into a summary already on screen.
 *
 * Counts come from the frame — it is the server's tally and two people can
 * react between one render and the next. Flags stay ours, because the frame
 * cannot know them. The one exception is the toggled emoji when WE are the
 * actor: this device may not be the one that pressed the button (a phone and a
 * browser signed in at once), and without that arm it would show a reaction it
 * doesn't think it made.
 */
fun applyReactionFrame(
    current: List<ReactionSummary>,
    update: ReactionUpdate,
    selfId: String?,
): List<ReactionSummary> {
    val mine = current.associate { it.emoji to it.you }
    val isActor = selfId != null && update.userId == selfId
    return update.counts.map { row ->
        ReactionSummary(
            emoji = row.emoji,
            count = row.count,
            you = if (isActor && row.emoji == update.emoji) update.reacted else mine[row.emoji] ?: false,
        )
    }
}
