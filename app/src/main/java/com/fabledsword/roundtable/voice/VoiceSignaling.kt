package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.models.wire.VoiceSignalData
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Outbound voice-* frame senders. Kept as top-level extensions on RealtimeClient
// (rather than methods) so the client's public surface — and its function budget —
// stays focused on transport; these just build JSON and hand it to send().

/** Announce joining the call in [roomId]; the server replies with voice-peers. */
fun RealtimeClient.sendVoiceJoin(roomId: String) = send(voiceRoomFrame("voice-join", roomId))

/** Ask to watch the share, or stop watching.
 *
 *  The ask can be REFUSED, and that is the point: the presenter uploads a
 *  separate copy per viewer, so the audience is a limit on somebody's home
 *  connection rather than on the server. Nothing arrives until this is sent —
 *  watching is opt-in, and silence is what "not watching" looks like.
 */
fun RealtimeClient.sendVoiceWatch(roomId: String, watching: Boolean) =
    send(voiceRoomFrame(if (watching) "voice-watch" else "voice-unwatch", roomId))

/** Leave the call in [roomId]. */
fun RealtimeClient.sendVoiceLeave(roomId: String) = send(voiceRoomFrame("voice-leave", roomId))

/** Ask the server for the current call rosters across the viewer's rooms. */
fun RealtimeClient.sendVoicePresenceSync() =
    send(buildJsonObject { put("type", "voice-presence-sync") }.toString())

/** Kick [target] from [roomId]'s call (moderators only; server re-checks). */
fun RealtimeClient.sendVoiceKick(roomId: String, target: String) =
    send(voiceTargetFrame("voice-kick", roomId, target))

/** Force-mute [target] in [roomId]'s call (moderators only; server re-checks). */
fun RealtimeClient.sendVoiceForceMute(roomId: String, target: String) =
    send(voiceTargetFrame("voice-force-mute", roomId, target))

/** Relay an SDP/ICE [data] payload to peer [target] in [roomId]. */
fun RealtimeClient.sendVoiceSignal(json: Json, roomId: String, target: String, data: VoiceSignalData) =
    send(
        buildJsonObject {
            put("type", "voice-signal")
            put("room_id", roomId)
            put("target", target)
            put("data", json.encodeToJsonElement(VoiceSignalData.serializer(), data))
        }.toString(),
    )

private fun voiceRoomFrame(type: String, roomId: String): String =
    buildJsonObject {
        put("type", type)
        put("room_id", roomId)
    }.toString()

private fun voiceTargetFrame(type: String, roomId: String, target: String): String =
    buildJsonObject {
        put("type", type)
        put("room_id", roomId)
        put("target", target)
    }.toString()
