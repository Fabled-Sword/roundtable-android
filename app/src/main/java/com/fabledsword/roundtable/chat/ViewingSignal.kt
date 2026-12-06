package com.fabledsword.roundtable.chat

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Say which room the viewer is looking at, or null for none.
 *
 * The server cannot work this out. It knows who is CONNECTED and it knows who
 * has read a room up to a point, and neither answers "are they looking at this
 * right now" — which is what decides whether something is worth interrupting
 * them over. See the server's chat/viewing.py. The registry is cleared when this
 * socket drops, so a reconnect has to say it again; ui/chat/ViewingRoomEffect
 * owns when that happens.
 *
 * An extension rather than a member of [RealtimeClient], following
 * voice/VoiceSignaling.kt: it needs nothing but the public `send`, and the class
 * is at detekt's eleven functions — which is the cap doing its job, since a
 * frame helper is not part of owning a socket.
 */
fun RealtimeClient.sendViewing(roomId: String?) =
    send(
        buildJsonObject {
            put("type", "viewing")
            if (roomId == null) put("room_id", JsonNull) else put("room_id", roomId)
        }.toString(),
    )
