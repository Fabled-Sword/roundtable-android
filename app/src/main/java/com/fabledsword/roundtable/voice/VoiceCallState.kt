package com.fabledsword.roundtable.voice

import com.fabledsword.roundtable.models.wire.VoiceSignalData
import org.webrtc.VideoTrack

/** A participant shown in the call UI. [id] is the user id; [name]/[avatarPath] fill
 *  in from the SDP signal as it arrives; [muted]/[speaking]/[quality] track live
 *  state ([quality] applies to remote peers; the self tile stays [ConnectionQuality.Unknown]). */
data class CallParticipant(
    val id: String,
    val name: String = "",
    val avatarPath: String? = null,
    val muted: Boolean = false,
    val speaking: Boolean = false,
    val quality: ConnectionQuality = ConnectionQuality.Unknown,
    // Their camera. Null is the ordinary case — a call where everybody is
    // audio-only is normal, not degraded.
    val videoTrack: VideoTrack? = null,
    // Their shared screen, separately: it is the thing being looked at rather
    // than a face in a row, and it gets different room on screen.
    val shareTrack: VideoTrack? = null,
)

/** The viewer's live voice-call state for the UI. A non-null [roomId] means the
 *  viewer is in (or joining) a call. [self] is the viewer's own tile (its
 *  [CallParticipant.speaking] tracks the live mic); [participants] are the remote
 *  peers. [inputMode] is how the mic decides to transmit. */
data class VoiceCallState(
    val roomId: String? = null,
    // Captured at join (the room screen knows it; nothing else does) so the
    // surfaces that follow the call out of the room — the shell strip and the
    // ongoing notification — can say WHERE the call is, not just that one exists.
    val roomName: String? = null,
    val connecting: Boolean = false,
    val muted: Boolean = false,
    val route: AudioRoute = AudioRoute.Speaker,
    val inputMode: InputMode = InputMode.OpenMic,
    val self: CallParticipant? = null,
    val participants: List<CallParticipant> = emptyList(),
) {
    val inCall: Boolean get() = roomId != null
}

/**
 * Put our identity and current mute on an OUTGOING frame.
 *
 * The mirror image of [mergeParticipant], and here beside it for that reason:
 * one folds identity into a frame we send, the other folds it out of one we
 * receive. Only SDP carries it — ICE frames are a stream of candidates and
 * repeating a name on each would be noise.
 */
internal fun VoiceSignalData.withIdentity(self: CallParticipant, muted: Boolean): VoiceSignalData =
    if (sdp == null) this else copy(name = self.name, avatarPath = self.avatarPath, muted = muted)

/** Fold identity/mute piggybacked on a signal frame into a peer's participant entry,
 *  keeping existing values when the frame omits a field (ICE frames carry none). */
internal fun mergeParticipant(
    existing: CallParticipant?,
    peerId: String,
    data: VoiceSignalData,
): CallParticipant {
    val base = existing ?: CallParticipant(id = peerId)
    return base.copy(
        name = data.name ?: base.name,
        avatarPath = data.avatarPath ?: base.avatarPath,
        muted = data.muted ?: base.muted,
    )
}
