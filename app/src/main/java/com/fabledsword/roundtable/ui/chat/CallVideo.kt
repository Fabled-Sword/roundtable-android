package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fabledsword.roundtable.voice.CallParticipant
import com.fabledsword.roundtable.voice.VoiceCallState
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

/**
 * The pictures in a call: cameras, and somebody else's shared screen.
 *
 * A ROW rather than a grid. On a phone the call bar sits above a conversation
 * people are reading, and a grid that grows downward takes the transcript's room
 * — one scrollable strip of tiles keeps the call's footprint the same whether
 * one person has their camera on or five do.
 *
 * Absent entirely when nobody is sending a picture, which is the ordinary case.
 */
@Composable
internal fun CallVideoStrip(
    participants: List<CallParticipant>,
    eglContext: EglBase.Context,
    modifier: Modifier = Modifier,
) {
    val withVideo = participants.filter { it.videoTrack != null }
    // At most one share per room, enforced server-side, so the first is the one.
    val shared = participants.firstOrNull { it.shareTrack != null }
    if (withVideo.isEmpty() && shared == null) return
    // A shared screen gets the full width, above the faces. It is the thing
    // being looked at; a face is context for it. Equal billing in one row makes
    // the screen — the only one whose detail matters — as small as a head.
    if (shared != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            VideoRenderer(
                track = shared.shareTrack,
                eglContext = eglContext,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (withVideo.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        items(withVideo, key = { it.id }) { participant ->
            Box(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .aspectRatio(TILE_ASPECT)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                VideoRenderer(
                    track = participant.videoTrack,
                    eglContext = eglContext,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = LABEL_SCRIM))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = participant.name.ifBlank { "…" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * One WebRTC track, drawn.
 *
 * **The renderer must be released, and must be released before the composable
 * goes.** It holds an EGL surface and a sink on the track; leaking either means
 * a decoder still writing frames into a view nobody can see, which shows up as
 * heat and battery rather than as a crash.
 *
 * [eglContext] is the process's ONE context — the same one the codecs were built
 * with. A frame decoded in one GL context cannot be drawn in another, and the
 * symptom of getting that wrong is a black tile with no error anywhere.
 */
@Composable
private fun VideoRenderer(
    track: VideoTrack?,
    eglContext: EglBase.Context,
    modifier: Modifier = Modifier,
) {
    if (track == null) return
    val holder = remember { RendererHolder() }
    DisposableEffect(track) {
        holder.attach(track)
        onDispose { holder.detach() }
    }
    AndroidView(
        modifier = modifier,
        factory = { context ->
            SurfaceViewRenderer(context).apply {
                init(eglContext, null)
                // FILL rather than FIT: a tile this small with letterboxing on
                // both sides shows almost nothing. Cropping a face is kinder
                // than shrinking it.
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                holder.bind(this)
            }
        },
        onRelease = { holder.release() },
    )
}

private const val TILE_ASPECT = 4f / 3f
private const val LABEL_SCRIM = 0.5f

/** A call participant's display name, for copy that has to name somebody. */
internal fun nameOfPeer(state: VoiceCallState, userId: String): String =
    (listOfNotNull(state.self) + state.participants)
        .firstOrNull { it.id == userId }
        ?.name
        ?.takeIf { it.isNotBlank() }
        ?: "Someone"
