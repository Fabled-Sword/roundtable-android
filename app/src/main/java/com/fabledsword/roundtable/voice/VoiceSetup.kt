package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.models.wire.PublicConfig
import org.webrtc.PeerConnection

/** The signed-in viewer as a call participant (empty fields if somehow unauthed). */
internal fun selfParticipant(auth: AuthController): CallParticipant {
    val user = auth.currentUser()
    return CallParticipant(
        id = user?.id ?: "",
        name = user?.displayName ?: "",
        avatarPath = user?.avatarPath,
    )
}

/** Assemble the ICE server list for a call: the instance's configured STUN servers
 *  plus, when TURN is available, freshly-minted TURN credentials. Fetched once per
 *  join (mirrors the web client). TURN fetch failures degrade to STUN-only. */
internal suspend fun buildIceServers(
    config: PublicConfig,
    repo: VoiceRepository,
): List<PeerConnection.IceServer> {
    val servers = config.iceServers.mapTo(mutableListOf()) {
        PeerConnection.IceServer.builder(it.urls).createIceServer()
    }
    if (config.voiceTurnAvailable) {
        runCatching { repo.turnCredentials() }.getOrNull()?.let { turn ->
            servers += PeerConnection.IceServer.builder(turn.urls)
                .setUsername(turn.username)
                .setPassword(turn.credential)
                .createIceServer()
        }
    }
    return servers
}
