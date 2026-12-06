package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.IceCandidateData
import com.fabledsword.roundtable.models.wire.SdpDescription
import com.fabledsword.roundtable.models.wire.VoiceSignalData
import org.webrtc.IceCandidate
import org.webrtc.SessionDescription

// WebRTC ↔ wire mappers. Note the web "candidate" field is org.webrtc's
// IceCandidate.sdp (the candidate line); sdpMid / sdpMLineIndex line up directly.

internal fun IceCandidate.toSignalData(): VoiceSignalData =
    VoiceSignalData(
        candidate = IceCandidateData(candidate = sdp, sdpMid = sdpMid, sdpMLineIndex = sdpMLineIndex),
    )

internal fun SessionDescription.toSignalData(): VoiceSignalData =
    VoiceSignalData(sdp = SdpDescription(type = type.canonicalForm(), sdp = description))

internal fun VoiceSignalData.toSessionDescription(): SessionDescription? =
    sdp?.let { SessionDescription(SessionDescription.Type.fromCanonicalForm(it.type), it.sdp) }

internal fun VoiceSignalData.toIceCandidate(): IceCandidate? =
    candidate?.let { IceCandidate(it.sdpMid ?: "", it.sdpMLineIndex ?: 0, it.candidate) }
