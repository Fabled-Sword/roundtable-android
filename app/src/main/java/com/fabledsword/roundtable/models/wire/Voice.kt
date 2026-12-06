package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.Serializable

/** An ICE server for a WebRTC PeerConnection. The public config seeds STUN entries
 *  ({urls} only); the TURN endpoint adds a relay with [username]/[credential]. The
 *  same shape serves both so the call can merge them into one ICE list. */
@Serializable
data class IceServer(
    val urls: List<String> = emptyList(),
    val username: String? = null,
    val credential: String? = null,
)

/** GET /api/voice/turn-credentials success body — ephemeral coturn REST creds,
 *  minted per join. A 204 (empty) response instead means STUN-only (voice off or
 *  no relay configured) and is modelled as a null repository result. */
@Serializable
data class TurnCredentials(
    val username: String = "",
    val credential: String = "",
    val ttl: Long = 0,
    val urls: List<String> = emptyList(),
)

/** An SDP offer/answer, mirrored verbatim from the web's RTCSessionDescription. */
@Serializable
data class SdpDescription(
    val type: String,
    val sdp: String,
)

/** A trickle-ICE candidate, mirrored from RTCIceCandidate.toJSON(). The camelCase
 *  keys match the web wire exactly, so no @SerialName is needed. */
@Serializable
data class IceCandidateData(
    val candidate: String,
    val sdpMid: String? = null,
    val sdpMLineIndex: Int? = null,
    val usernameFragment: String? = null,
)

/** The opaque `data` blob of a voice-signal frame. The server relays it verbatim,
 *  so this must match the web client field-for-field: [sdp] xor [candidate] carries
 *  the WebRTC payload, while identity ([name]/[avatarPath]) and [muted] piggyback on
 *  SDP frames (a standalone {muted} frame is also sent on each mute toggle). */
@Serializable
data class VoiceSignalData(
    val sdp: SdpDescription? = null,
    val candidate: IceCandidateData? = null,
    val name: String? = null,
    val avatarPath: String? = null,
    val muted: Boolean? = null,
)

/** A voice-call participant from a voice-presence roster. Identity is
 *  server-authoritative; the camelCase avatarPath matches the wire.
 *
 *  This roster is the ONLY authoritative identity in a call — [VoiceSignalData]
 *  carries a name and an avatar too, but a peer asserts those about itself. That
 *  is tolerable for a label and not for [handle], which is the address a profile
 *  is opened at: a peer that could assert one could send a viewer to somebody
 *  else's page. So the handle travels here, from the server, and never over the
 *  signalling blob. */
@Serializable
data class VoiceParticipant(
    val id: String,
    val name: String = "",
    val handle: String = "",
    val avatarPath: String? = null,
)
