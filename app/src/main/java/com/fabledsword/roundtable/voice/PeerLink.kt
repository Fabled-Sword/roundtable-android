package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.VoiceSignalData
import org.webrtc.AudioTrack
import org.webrtc.AudioTrackSink
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.RTCStats
import org.webrtc.RTCStatsReport
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack

/**
 * One RTCPeerConnection to a single remote peer in the mesh. Per the server's glare
 * rule the newcomer offers and the present peer answers, so only one side calls
 * [offer]; the other reacts in [onRemoteSignal]. Remote ICE candidates are queued
 * until the remote description is set (adding them earlier fails).
 *
 * All PeerConnection/SDP callbacks fire on WebRTC's signaling thread, so the supplied
 * [onLocalSignal] / [onClosed] lambdas must be thread-safe (they marshal to the
 * caller's scope). The peer's incoming audio is metered into [remoteLevel] from a
 * sink on that same thread. Outbound SDP frames carry only sdp/candidate here; the
 * session layer enriches them with self identity + mute before sending.
 */
internal class PeerLink(
    val peerId: String,
    private val onLocalSignal: (VoiceSignalData) -> Unit,
    private val onClosed: (String) -> Unit,
    localTrack: AudioTrack,
    openConnection: (PeerConnection.Observer) -> PeerConnection?,
) {
    private val pendingIce = PendingIce<IceCandidate>()

    // Latest RMS (0..1) of this peer's incoming audio, written on WebRTC's audio
    // thread and polled by the session for the speaking ring.
    @Volatile
    var remoteLevel = 0f
        private set

    /**
     * Whether this side gives way when two offers cross.
     *
     * Audio needed no such rule: the server decided who offers (the newcomer)
     * and nobody ever re-offered. A camera can be switched on by either side at
     * any moment, so both CAN offer at once — and one of them has to yield or
     * both connections wedge half-negotiated.
     *
     * The join relationship already gives a stable opposite answer: whoever
     * dialled is impolite, whoever was already present is polite.
     */
    var polite = false

    private var makingOffer = false

    /** This peer's CAMERA, or null while they have none on. */
    @Volatile
    var remoteVideo: VideoTrack? = null
        private set

    /** This peer's SHARED SCREEN, separately.
     *
     *  Two slots rather than one because a person can send both at once. With a
     *  single slot the second track to arrive overwrote the first, and ending a
     *  share blanked that person's camera tile along with it. */
    @Volatile
    var remoteShare: VideoTrack? = null
        private set

    /** Which media stream carries the room's shared screen, as relayed by the
     *  server. Null until somebody shares — and everything is a camera until
     *  then, because a receiver cannot tell the two apart from the track. */
    @Volatile
    var shareStreamId: String? = null

    private var localVideoSender: RtpSender? = null

    private var remoteTrack: AudioTrack? = null
    private var desiredVolume = DEFAULT_GAIN
    private val remoteSink = AudioTrackSink { audioData, bitsPerSample, _, _, _, _ ->
        if (bitsPerSample == BITS_PER_SAMPLE) remoteLevel = rms16(audioData)
    }

    // Connection health graded from getStats deltas; polled by the session.
    @Volatile
    var quality = ConnectionQuality.Unknown
        private set

    private var statsCursor = StatsCursor()

    private val observer = object : PeerObserver() {
        override fun onIceCandidate(candidate: IceCandidate) = onLocalSignal(candidate.toSignalData())

        override fun onAddTrack(receiver: RtpReceiver, mediaStreams: Array<out MediaStream>) {
            when (val track = receiver.track()) {
                is AudioTrack -> {
                    remoteTrack = track
                    track.addSink(remoteSink)
                    track.setVolume(desiredVolume)
                }
                // Held rather than rendered here: this runs on WebRTC's thread,
                // and the surface it will be drawn on belongs to a composable
                // that may not exist yet.
                is VideoTrack ->
                    if (mediaStreams.any { it.id == shareStreamId }) {
                        remoteShare = track
                    } else {
                        remoteVideo = track
                    }
                else -> Unit
            }
        }

        override fun onRemoveTrack(receiver: RtpReceiver) {
            when (receiver.track()) {
                remoteShare -> remoteShare = null
                remoteVideo -> remoteVideo = null
                else -> Unit
            }
        }

        override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
            val dead = newState == PeerConnection.PeerConnectionState.FAILED ||
                newState == PeerConnection.PeerConnectionState.CLOSED
            if (dead) onClosed(peerId)
        }
    }

    private val connection: PeerConnection =
        requireNotNull(openConnection(observer)) { "Failed to create PeerConnection for $peerId" }

    init {
        connection.addTrack(localTrack, listOf(STREAM_ID))
    }

    /** Create and send an SDP offer to this peer (the newcomer side of the glare rule). */
    fun offer() {
        makingOffer = true
        connection.createOffer(
            object : SdpCallbacks() {
                override fun onCreateSuccess(description: SessionDescription?) {
                    description?.let(::setLocalAndSignal)
                    makingOffer = false
                }

                override fun onCreateFailure(error: String?) {
                    makingOffer = false
                }
            },
            MediaConstraints(),
        )
    }

    /** Apply an inbound SDP/ICE payload relayed from this peer. */
    fun onRemoteSignal(data: VoiceSignalData) {
        data.toSessionDescription()?.let(::applyRemoteSdp)
        data.toIceCandidate()?.let { candidate ->
            pendingIce.submit(candidate) { connection.addIceCandidate(it) }
        }
    }

    /**
     * Add or remove our camera on this connection, and re-offer.
     *
     * Removing means removing the SENDER, not just stopping the track: a stopped
     * track keeps its transceiver, and the far side would hold a dead tile until
     * something else happened to renegotiate.
     */
    fun setLocalVideo(track: VideoTrack?) {
        val existing = localVideoSender
        if (track == null) {
            if (existing != null) connection.removeTrack(existing)
            localVideoSender = null
        } else if (existing == null) {
            localVideoSender = connection.addTrack(track, listOf(STREAM_ID))
        } else {
            return // Already sending this one; nothing changed, so no re-offer.
        }
        offer()
    }

    /** Sample WebRTC stats and re-grade [quality] (called on a timer by the session). */
    fun pollStats() {
        connection.getStats { report ->
            val graded = gradeStats(report, statsCursor)
            quality = graded.quality
            statsCursor = graded.cursor
        }
    }

    /** Set this peer's playback gain (1.0 = 100%); applies once the track arrives. */
    fun setVolume(fraction: Double) {
        desiredVolume = fraction
        remoteTrack?.setVolume(fraction)
    }

    /** Tear down the connection to this peer. */
    fun close() {
        remoteTrack?.removeSink(remoteSink)
        remoteTrack = null
        connection.close()
        connection.dispose()
    }


    private fun applyRemoteSdp(sdp: SessionDescription) {
        // Perfect negotiation. Now that either side can re-offer (a camera going
        // on), an offer arriving while ours is outstanding is expected rather
        // than exceptional — and exactly one side has to give way or both wedge
        // half-negotiated. The impolite side keeps its own offer; the polite one
        // drops what it was doing and takes theirs.
        val collision = sdp.type == SessionDescription.Type.OFFER &&
            (makingOffer || connection.signalingState() != PeerConnection.SignalingState.STABLE)
        if (collision && !polite) return
        connection.setRemoteDescription(
            object : SdpCallbacks() {
                override fun onSetSuccess() {
                    pendingIce.flush { connection.addIceCandidate(it) }
                    if (sdp.type == SessionDescription.Type.OFFER) answer()
                }
            },
            sdp,
        )
    }

    private fun answer() {
        connection.createAnswer(
            object : SdpCallbacks() {
                override fun onCreateSuccess(description: SessionDescription?) {
                    description?.let(::setLocalAndSignal)
                }
            },
            MediaConstraints(),
        )
    }

    private fun setLocalAndSignal(description: SessionDescription) {
        connection.setLocalDescription(
            object : SdpCallbacks() {
                override fun onSetSuccess() = onLocalSignal(description.toSignalData())
            },
            description,
        )
    }

    private companion object {
        const val STREAM_ID = "roundtable-voice"
        const val BITS_PER_SAMPLE = 16
        const val DEFAULT_GAIN = 1.0
    }
}
