package com.fabledsword.roundtable.ui.chat

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.voice.CallParticipant
import com.fabledsword.roundtable.voice.ConnectionQuality
import com.fabledsword.roundtable.voice.InputMode
import com.fabledsword.roundtable.voice.VoiceCallState
import kotlin.math.roundToInt

/** The in-room active-call panel: participant tiles + controls, shown only while the
 *  viewer is in this room's call. Starting or joining a call lives in the header
 *  [VoiceCallButton]. Also hosts the voice-error toast. Renders nothing (but stays
 *  mounted for the toast) when not in a call; hidden when voice is disabled. */
@Composable
fun VoiceCallBar(
    roomId: String,
    canModerate: Boolean,
    // A face in a call is a route to the person behind it — the third and last
    // surface that showed you somebody and gave you no way to reach them.
    onOpenPerson: (Author) -> Unit,
    viewModel: VoiceCallViewModel = hiltViewModel(),
) {
    val enabled by viewModel.voiceEnabled.collectAsStateWithLifecycle()
    if (!enabled) return
    val call by viewModel.state.collectAsStateWithLifecycle()
    // Wanted in BOTH branches now: it is the server's roster, and the only place
    // a handle comes from, in the call or outside it.
    val rosters by viewModel.rosters.collectAsStateWithLifecycle()

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.errors.collect { code ->
            val message = when (code) {
                "voice_disabled" -> "Voice calls are disabled on this server."
                "not_a_member" -> "You're not a member of this room."
                "share_full" -> "That share is full — the presenter's connection can't carry more."
                "share_dropped" -> "The presenter stopped sharing with you."
                else -> "Voice call error."
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    if (call.roomId == roomId) {
        InCallPanel(call, viewModel, canModerate, rosters[roomId].orEmpty(), onOpenPerson)
        // Only while actually in the call. The clip is delivered to the call's
        // participants, so a board you could press without being in one would
        // be a button that fires into silence.
        SoundboardPanel(roomId = roomId)
    } else {
        WhoIsInTheCall(rosters[roomId].orEmpty(), viewModel.baseUrl, onOpenPerson)
    }
}

/** The header call control: a phone button that starts a call, or joins one already
 *  live in the room (badged with the participant count). Hidden while the viewer is
 *  already in this room's call, since the in-call panel then holds the controls. */
@Composable
fun VoiceCallButton(roomId: String, roomName: String, viewModel: VoiceCallViewModel = hiltViewModel()) {
    val enabled by viewModel.voiceEnabled.collectAsStateWithLifecycle()
    if (!enabled) return
    val call by viewModel.state.collectAsStateWithLifecycle()
    if (call.roomId == roomId) return
    val rosters by viewModel.rosters.collectAsStateWithLifecycle()
    val liveCount = rosters[roomId].orEmpty().size

    // Re-launching the permission when already granted returns immediately (no dialog).
    val currentRoom by rememberUpdatedState(roomId)
    val currentName by rememberUpdatedState(roomName)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.join(currentRoom, currentName)
    }
    IconButton(onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) }) {
        BadgedBox(badge = { if (liveCount > 0) Badge { Text("$liveCount") } }) {
            Icon(
                imageVector = Icons.Outlined.Call,
                contentDescription = if (liveCount > 0) "Join voice call" else "Start voice call",
                tint = if (liveCount > 0) MaterialTheme.colorScheme.primary else LocalContentColor.current,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InCallPanel(
    state: VoiceCallState,
    viewModel: VoiceCallViewModel,
    canModerate: Boolean,
    roster: List<VoiceParticipant>,
    onOpenPerson: (Author) -> Unit,
) {
    val volumes by viewModel.volumes.collectAsStateWithLifecycle()
    var volumePeer by remember { mutableStateOf<String?>(null) }
    val baseUrl = viewModel.baseUrl
    val videoAllowed by viewModel.videoAllowed.collectAsStateWithLifecycle()
    val cameraOn by viewModel.cameraOn.collectAsStateWithLifecycle()
    val shareOwner by viewModel.shareOwner.collectAsStateWithLifecycle()
    val watching by viewModel.watchingShare.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CallControlRow(state, viewModel, videoAllowed, cameraOn, viewModel::setCamera)
        InputModeRow(state.inputMode, viewModel::setInputMode)
        if (state.inputMode == InputMode.PushToTalk) {
            PushToTalkButton({ viewModel.setPttHeld(true) }, { viewModel.setPttHeld(false) })
        }
        // Somebody is sharing. Nothing appears until you ask — their connection
        // carries a separate copy per viewer, so this is the one thing in the app
        // where looking at something costs somebody else something.
        shareOwner?.takeIf { it != state.self?.id }?.let { owner ->
            ShareOffer(nameOfPeer(state, owner), watching) { viewModel.watchShare(!watching) }
        }
        // Pictures above the name chips: a face is what you look at, a chip is
        // what you check.
        CallVideoStrip(
            participants = listOfNotNull(state.self) + state.participants,
            eglContext = viewModel.eglContext,
        )
        // Self first so the viewer sees their own tile immediately; muted mirrors state.
        val tiles = listOfNotNull(state.self?.copy(muted = state.muted)) + state.participants
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            tiles.forEach { participant ->
                // Tapping a remote tile toggles its volume slider (self isn't clickable).
                ParticipantChip(participant, baseUrl, isSelf = participant.id == state.self?.id) {
                    volumePeer = participant.id.takeUnless { it == volumePeer }
                }
            }
        }
        state.participants.firstOrNull { it.id == volumePeer }?.let { peer ->
            // Who they are comes from the server roster, never from the mesh —
            // see VoiceParticipant. Null only in the moment before it lands.
            val who = roster.firstOrNull { it.id == peer.id }?.toAuthor()
            PeerActionRow(peer, volumes[peer.id] ?: DEFAULT_VOLUME, canModerate, viewModel, who, onOpenPerson)
        }
        if (state.participants.isEmpty()) {
            Text(
                text = "Waiting for others to join…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CallControlRow(
    state: VoiceCallState,
    viewModel: VoiceCallViewModel,
    videoAllowed: Boolean,
    cameraOn: Boolean,
    onCamera: (Boolean) -> Unit,
) {
    var routeMenu by remember { mutableStateOf(false) }
    // Available outputs are effectively static during a call — query once on open.
    val routes = remember { viewModel.audioRoutes }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (state.connecting) "Connecting…" else "In call",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { routeMenu = true }) {
                Icon(Icons.Outlined.VolumeUp, contentDescription = "Audio output: ${state.route.name}")
            }
            DropdownMenu(expanded = routeMenu, onDismissRequest = { routeMenu = false }) {
                routes.forEach { route ->
                    DropdownMenuItem(
                        text = { Text(route.name) },
                        onClick = {
                            viewModel.setRoute(route)
                            routeMenu = false
                        },
                    )
                }
            }
        }
        IconButton(onClick = viewModel::toggleMute) {
            Icon(
                imageVector = if (state.muted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                contentDescription = if (state.muted) "Unmute" else "Mute",
            )
        }
        // Only where the instance allows cameras — the server has already ANDed
        // that with voice being on, so this single flag is the whole gate.
        if (videoAllowed) {
            IconButton(onClick = { onCamera(!cameraOn) }) {
                Icon(
                    imageVector = if (cameraOn) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff,
                    contentDescription = if (cameraOn) "Turn camera off" else "Turn camera on",
                )
            }
        }
        FilledTonalButton(shape = ButtonShape, onClick = viewModel::leave) {
            Icon(Icons.Outlined.CallEnd, contentDescription = null)
            Spacer(Modifier.size(4.dp))
            Text("Leave")
        }
    }
}

@Composable
private fun InputModeRow(current: InputMode, onSelect: (InputMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = current == InputMode.OpenMic,
            onClick = { onSelect(InputMode.OpenMic) },
            label = { Text("Open mic") },
        )
        FilterChip(
            selected = current == InputMode.VoiceActivity,
            onClick = { onSelect(InputMode.VoiceActivity) },
            label = { Text("Voice") },
        )
        FilterChip(
            selected = current == InputMode.PushToTalk,
            onClick = { onSelect(InputMode.PushToTalk) },
            label = { Text("Push to talk") },
        )
    }
}

@Composable
private fun PushToTalkButton(onPress: () -> Unit, onRelease: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPress()
                        tryAwaitRelease()
                        onRelease()
                    },
                )
            }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Hold to talk",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun ParticipantChip(
    participant: CallParticipant,
    baseUrl: String?,
    isSelf: Boolean = false,
    onClick: () -> Unit = {},
) {
    Column(
        modifier = if (isSelf) Modifier else Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AvatarCircle(participant, baseUrl)
        Text(
            text = if (isSelf) "You" else participant.name.ifBlank { "Guest" },
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AvatarCircle(participant: CallParticipant, baseUrl: String?) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            // A 0.dp border draws nothing — the ring appears only while speaking.
            .border(if (participant.speaking) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val avatar = mediaUrl(baseUrl, participant.avatarPath)
        if (avatar != null) {
            AsyncImage(
                model = avatar,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = participant.name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (participant.muted) {
            Icon(
                imageVector = Icons.Outlined.MicOff,
                contentDescription = "Muted",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp),
            )
        }
        if (participant.quality != ConnectionQuality.Unknown) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        when (participant.quality) {
                            ConnectionQuality.Poor -> MaterialTheme.colorScheme.error
                            ConnectionQuality.Fair -> MaterialTheme.colorScheme.tertiary
                            else -> MaterialTheme.colorScheme.primary
                        },
                    ),
            )
        }
    }
}

/** The share on offer, and the button that accepts it. Lifted out of InCallPanel,
 *  which is at detekt's sixty-line ceiling and had no room for the roster this
 *  change hands it. */
@Composable
private fun ShareOffer(sharer: String, watching: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "$sharer is sharing their screen",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(shape = ButtonShape, onClick = onToggle) {
            Text(if (watching) "Stop watching" else "Watch")
        }
    }
}

@Composable
private fun PeerActionRow(
    peer: CallParticipant,
    volume: Float,
    canModerate: Boolean,
    viewModel: VoiceCallViewModel,
    person: Author?,
    onOpenPerson: (Author) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(peer.name.ifBlank { "Guest" }, style = MaterialTheme.typography.labelMedium)
            Slider(
                value = volume,
                onValueChange = { viewModel.setPeerVolume(peer.id, it) },
                valueRange = 0f..MAX_VOLUME,
                modifier = Modifier.weight(1f),
            )
            Text("${(volume * PERCENT).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
        }
        // The PERSON, above the moderation row: this is what any member can do,
        // and the destructive pair stays last where a thumb is least likely to
        // land on it by accident. One row rather than two buttons because the
        // app already has a person sheet — the same one a face in the transcript
        // opens — and it carries Message and View profile with the busy and
        // error handling they need.
        person?.let { who ->
            TextButton(onClick = { onOpenPerson(who) }) { Text("Message or profile") }
        }
        if (canModerate) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { viewModel.forceMute(peer.id) }) { Text("Mute") }
                TextButton(onClick = { viewModel.kick(peer.id) }) { Text("Remove") }
            }
        }
    }
}

private const val DEFAULT_VOLUME = 1f
private const val MAX_VOLUME = 1.5f
private const val PERCENT = 100
