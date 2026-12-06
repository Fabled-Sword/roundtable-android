package com.fabledsword.roundtable.voice

import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaStream
import org.webrtc.PeerConnection

/** A [PeerConnection.Observer] with no-op defaults for the ten required callbacks so
 *  a call site overrides only the few it needs (onIceCandidate / onAddTrack /
 *  onConnectionChange). Keeps each anonymous observer small (an object implementing
 *  the full interface would exceed the per-object function budget). */
internal open class PeerObserver : PeerConnection.Observer {
    override fun onSignalingChange(newState: PeerConnection.SignalingState) = Unit
    override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState) = Unit
    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
    override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState) = Unit
    override fun onIceCandidate(candidate: IceCandidate) = Unit
    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
    override fun onAddStream(stream: MediaStream) = Unit
    override fun onRemoveStream(stream: MediaStream) = Unit
    override fun onDataChannel(dataChannel: DataChannel) = Unit
    override fun onRenegotiationNeeded() = Unit
}
