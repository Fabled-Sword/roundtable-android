package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.models.wire.VoiceSignalData
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** A decoded inbound voice-* WebSocket frame. Chat frames parse to null here (and
 *  voice frames parse to null in [com.fabledsword.roundtable.chat.parseRealtimeEvent]);
 *  every voice frame names the [roomId] it targets so the controller can filter to
 *  the connected call in one place. */
sealed interface VoiceInbound {
    val roomId: String

    /** Sent to a newcomer: the peers already present. The newcomer OFFERS to each. */
    data class Peers(override val roomId: String, val peers: List<String>) : VoiceInbound

    /** Someone joined after us — wait for THEIR offer (do not offer to them). */
    data class PeerJoined(override val roomId: String, val userId: String) : VoiceInbound

    /** A peer left or was kicked — tear down its connection. */
    data class PeerLeft(override val roomId: String, val userId: String) : VoiceInbound

    /** A relayed SDP/ICE payload from peer [from]. */
    data class Signal(override val roomId: String, val from: String, val data: VoiceSignalData) : VoiceInbound

    /** We were kicked by [by] — tear down locally, do NOT send voice-leave. */
    data class Kicked(override val roomId: String, val by: String) : VoiceInbound

    /** We were force-muted by [by] — disable our own track. */
    data class ForceMuted(override val roomId: String, val by: String) : VoiceInbound

    /** A signaling error: "voice_disabled" | "not_a_member" | "forbidden". */
    data class Error(override val roomId: String, val error: String) : VoiceInbound

    /** Who is sharing their screen here, or null when the share ended. Sent to
     *  everyone in the call INCLUDING a newcomer — a share already running
     *  predates their connection to any peer, so no peer can tell them. */
    data class Share(
        override val roomId: String,
        val userId: String?,
        // Which media stream is the screen. Without it a receiver cannot tell
        // a shared screen from the same person's camera.
        val streamId: String? = null,
    ) : VoiceInbound

    /** The presenter stopped sending to US. Said rather than letting the picture
     *  stop: a stream that dies unexplained reads as a fault, and this was a
     *  choice somebody made. */
    data class Dropped(override val roomId: String) : VoiceInbound

    /** The call roster for [roomId] (broadcast to all room members; empty = ended). */
    data class Presence(override val roomId: String, val participants: List<VoiceParticipant>) : VoiceInbound
}

/** Decode a raw WS frame into a [VoiceInbound], or null for non-voice/unparseable
 *  frames. Mirrors the web client's voice onEvent dispatch. The dispatch is split
 *  into two smaller when-tables (lifecycle vs relay) to stay under the complexity
 *  cap. */
fun parseVoiceFrame(json: Json, raw: String): VoiceInbound? {
    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
    return obj.str("room_id")?.let { room ->
        lifecycleFrame(obj, room) ?: relayFrame(json, obj, room)
    }
}

/** Roster / peer-membership frames (no SDP payload). */
private fun lifecycleFrame(obj: JsonObject, room: String): VoiceInbound? =
    when (obj.str("type")) {
        "voice-peers" -> VoiceInbound.Peers(room, obj.strList("peers"))
        "voice-peer-joined" -> obj.str("user_id")?.let { VoiceInbound.PeerJoined(room, it) }
        "voice-peer-left" -> obj.str("user_id")?.let { VoiceInbound.PeerLeft(room, it) }
        // user_id is deliberately nullable here — its absence IS the "share
        // ended" signal, so `?.let` would silently drop the end of a share.
        "voice-share" -> VoiceInbound.Share(room, obj.str("user_id"), obj.str("stream_id"))
        "voice-dropped" -> VoiceInbound.Dropped(room)
        else -> null
    }

/** Signal relay, moderation, error, and presence-roster frames. */
private fun relayFrame(json: Json, obj: JsonObject, room: String): VoiceInbound? =
    when (obj.str("type")) {
        "voice-signal" -> signalFrame(json, obj, room)
        "voice-kicked" -> obj.str("by")?.let { VoiceInbound.Kicked(room, it) }
        "voice-force-muted" -> obj.str("by")?.let { VoiceInbound.ForceMuted(room, it) }
        "voice-error" -> obj.str("error")?.let { VoiceInbound.Error(room, it) }
        "voice-presence" -> VoiceInbound.Presence(room, participantList(json, obj))
        else -> null
    }

private fun signalFrame(json: Json, obj: JsonObject, room: String): VoiceInbound? {
    val from = obj.str("from") ?: return null
    val data = obj.decode(json, "data", VoiceSignalData.serializer())
    return if (data == null) null else VoiceInbound.Signal(room, from, data)
}

private fun participantList(json: Json, obj: JsonObject): List<VoiceParticipant> =
    obj.decode(json, "participants", ListSerializer(VoiceParticipant.serializer())) ?: emptyList()

/** Fold a voice-presence frame into the roster map — an empty roster removes the
 *  room (its call ended); a non-empty roster replaces it. */
internal fun applyPresence(
    current: Map<String, List<VoiceParticipant>>,
    presence: VoiceInbound.Presence,
): Map<String, List<VoiceParticipant>> =
    if (presence.participants.isEmpty()) {
        current - presence.roomId
    } else {
        current + (presence.roomId to presence.participants)
    }

private fun <T> JsonObject.decode(json: Json, key: String, serializer: KSerializer<T>): T? =
    this[key]?.let { runCatching { json.decodeFromJsonElement(serializer, it) }.getOrNull() }

private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.strList(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()

/** What applying a frame may need to do to the CALL rather than to the session:
 *  end it, mute us, or surface an error. Passed in so the dispatch below is a
 *  pure function of the frame and doesn't reach back into the controller. */
internal class VoiceFrameHooks(
    val teardown: () -> Unit,
    val setMuted: (Boolean) -> Unit,
    val onError: (String) -> Unit,
    val onShare: (String?) -> Unit,
    val onDropped: () -> Unit,
)

/**
 * Apply one inbound voice frame.
 *
 * A dispatch over the sealed type, so it lives beside that type rather than in
 * the controller — which was at detekt's eleven-function ceiling, and where this
 * was the piece least about controlling anything.
 *
 * A frame for a room we are not in is dropped: the socket is app-wide and a
 * roster for somewhere else is somebody else's business.
 */
internal fun applyFrame(frame: VoiceInbound, session: VoiceSession?, hooks: VoiceFrameHooks) {
    if (session == null || frame.roomId != session.roomId) return
    when (frame) {
        is VoiceInbound.Peers -> session.onPeers(frame.peers)
        is VoiceInbound.PeerJoined -> Unit // wait for their offer (glare rule)
        is VoiceInbound.PeerLeft -> session.onPeerLeft(frame.userId)
        is VoiceInbound.Signal -> session.onSignal(frame.from, frame.data)
        is VoiceInbound.Kicked -> hooks.teardown() // already removed server-side
        is VoiceInbound.ForceMuted -> hooks.setMuted(true)
        is VoiceInbound.Error -> if (frame.error != VOICE_FORBIDDEN) {
            hooks.onError(frame.error)
            hooks.teardown()
        }
        is VoiceInbound.Share -> {
            session.shareStreamId = frame.streamId
            hooks.onShare(frame.userId)
        }
        is VoiceInbound.Dropped -> hooks.onDropped()
        is VoiceInbound.Presence -> Unit // app-global roster handled by VoicePresence
    }
}

/** A refused moderation action by somebody who is happily in the call — not a
 *  reason to drop them out of it. */
private const val VOICE_FORBIDDEN = "forbidden"
