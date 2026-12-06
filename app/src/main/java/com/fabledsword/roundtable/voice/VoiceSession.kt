package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.VoiceSignalData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.PeerConnection

/**
 * One active voice call: the mesh of [PeerLink]s to the other participants plus the
 * shared local mic track. Per the glare rule the newcomer offers (voice-peers →
 * [onPeers]) and present peers answer (an inbound offer via [onSignal] lazily creates
 * their link). All map mutations run on [uiScope] (Main); the PeerConnection callbacks
 * that fire on the signaling thread marshal back through it.
 */
internal class VoiceSession(
    val roomId: String,
    private val engine: VoiceEngine,
    private val camera: CameraCapture,
    private val self: CallParticipant,
    private val iceServers: List<PeerConnection.IceServer>,
    private val uiScope: CoroutineScope,
    private val onChanged: () -> Unit,
    private val send: (target: String, data: VoiceSignalData) -> Unit,
) {
    private val links = linkedMapOf<String, PeerLink>()
    private val info = linkedMapOf<String, CallParticipant>()

    var muted: Boolean = false
        private set

    val participants: List<CallParticipant> get() = info.values.toList()

    private var statsTick = 0
    private var latestVolumes: Map<String, Float> = emptyMap()

    /**
     * Which media stream is the shared screen, as relayed by the server.
     *
     * A property rather than a setter function — this is state, not an action,
     * and saying so keeps the class under detekt's ceiling honestly rather than
     * by shuffling something else out.
     *
     * Assigning pushes it to every link, because the sorting happens where the
     * track ARRIVES. Only the sharer knows which of its streams is the screen; a
     * receiver cannot tell a screen from a camera by looking at the track. Held
     * here as well so a peer connecting DURING a share sorts its tracks too.
     */
    var shareStreamId: String? = null
        set(value) {
            field = value
            links.values.forEach { it.shareStreamId = value }
        }

    // Poll each peer's incoming-audio RMS (250ms, speaking rings) and its WebRTC
    // stats (every 3000ms, connection quality). Runs on [uiScope] so map edits stay
    // on Main; the volatile levels/quality are written on WebRTC threads.
    private val metersJob: Job = uiScope.launch {
        while (true) {
            delay(SPEAKING_INTERVAL_MS)
            if (statsTick % STATS_EVERY_TICKS == 0) links.values.forEach { it.pollStats() }
            statsTick++
            pollMeters()
        }
    }

    /** Offer to each peer already present when we joined (the newcomer side). */
    fun onPeers(ids: List<String>) = ids.forEach { linkFor(it, offer = true) }

    /** A peer left or was kicked — drop its connection. */
    fun onPeerLeft(peerId: String) = removePeer(peerId)

    /** Apply a relayed SDP/ICE payload, lazily creating the answering link. */
    fun onSignal(from: String, data: VoiceSignalData) {
        info[from] = mergeParticipant(info[from], from, data)
        linkFor(from, offer = false).onRemoteSignal(data)
        onChanged()
    }

    /** Record the mute state (so enriched SDP frames carry it) and tell every peer.
     *  The actual mic gating is applied by [MicGate], which composes mute with the
     *  input mode. */
    fun setMuted(value: Boolean) {
        muted = value
        links.keys.forEach { send(it, VoiceSignalData(muted = value)) }
    }

    /** Apply per-peer playback volumes to the active links and remember them, so a
     *  peer that connects later still picks up its stored volume. */
    fun applyVolumes(volumes: Map<String, Float>) {
        latestVolumes = volumes
        links.forEach { (id, link) -> volumes[id]?.let { link.setVolume(it.toDouble()) } }
    }

    /** Close every peer connection and clear the mesh. */
    /**
     * Put this device's camera on every connection, or take it off all of them.
     *
     * Each link re-offers for itself, which is the moment two sides can collide —
     * see PeerLink's politeness rule. A camera that fails to open leaves the call
     * exactly as it was.
     */
    fun setCamera(on: Boolean) {
        val track = if (on) camera.start() else null
        if (on && track == null) return
        links.values.forEach { it.setLocalVideo(track) }
        if (!on) camera.stop()
        onChanged()
    }

    fun close() {
        metersJob.cancel()
        links.values.forEach { it.close() }
        links.clear()
        // A camera left running after a call is a capture light on somebody's
        // phone with nothing behind it.
        camera.stop()
        info.clear()
    }

    private fun linkFor(peerId: String, offer: Boolean): PeerLink =
        links[peerId] ?: createLink(peerId).also { link ->
            // Whoever dials is the impolite side of the pair — it keeps its own
            // offer when two cross. The other end reaches this same line with
            // offer=false and records the opposite, which is what makes the rule
            // agree across the two devices without anyone coordinating it.
            link.polite = !offer
            if (offer) link.offer()
        }

    private fun createLink(peerId: String): PeerLink {
        info.getOrPut(peerId) { CallParticipant(id = peerId) }
        val link = PeerLink(
            peerId = peerId,
            onLocalSignal = { data -> send(peerId, data.withIdentity(self, muted)) },
            onClosed = { closed -> uiScope.launch { removePeer(closed) } },
            localTrack = engine.startLocalAudio(),
            openConnection = { observer -> engine.createPeerConnection(iceServers, observer) },
        )
        links[peerId] = link
        link.shareStreamId = shareStreamId
        latestVolumes[peerId]?.let { link.setVolume(it.toDouble()) }
        onChanged()
        return link
    }

    private fun removePeer(peerId: String) {
        links.remove(peerId)?.close()
        info.remove(peerId)
        onChanged()
    }

    // Refresh each peer's speaking flag (from its audio level; a muted peer never
    // shows as speaking) and connection quality. Only signals a UI change when
    // something actually flipped, to avoid churning recompositions every tick.
    private fun pollMeters() {
        var changed = false
        links.forEach { (id, link) ->
            val participant = info[id] ?: return@forEach
            val speaking = link.remoteLevel > SPEAKING_RMS && !participant.muted
            val updated = participant.copy(
                speaking = speaking,
                quality = link.quality,
                videoTrack = link.remoteVideo,
                shareTrack = link.remoteShare,
            )
            if (updated != participant) {
                info[id] = updated
                changed = true
            }
        }
        if (changed) onChanged()
    }

    private companion object {
        const val STATS_EVERY_TICKS = 12 // getStats every 3000ms (12 × 250ms meter ticks)
    }

}
