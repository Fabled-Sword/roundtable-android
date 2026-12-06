package com.fabledsword.roundtable.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.chat.VoiceCallViewModel
import com.fabledsword.roundtable.voice.VoiceCallState

/**
 * The live call, wherever the user is. Rendered by the shell at the bottom of
 * every screen EXCEPT the call's own room (whose in-call panel holds the full
 * controls) — so mute and leave never have to be hunted for, and the strip
 * itself is the way back. The call already survives leaving the screen (it
 * lives in [com.fabledsword.roundtable.voice.VoiceController] under a
 * foreground service); this makes it visible, not alive.
 */
/**
 * Who you are actually with, rather than that a call exists.
 *
 * This strip only ever shows YOUR call, so the names come from the live mesh —
 * the same place the in-call panel reads them. Somebody outside a call has no
 * audio from anyone and gets the plain roster instead (see CallRosterStrip);
 * this is the surface where knowing who is here costs nothing.
 */
private fun withYou(call: VoiceCallState): String {
    val names = call.participants.map { it.name.ifBlank { "Someone" } }
    return when {
        names.isEmpty() -> "Just you — tap to open"
        names.size == 1 -> "With ${names[0]} — tap to open"
        else -> "With ${names.dropLast(1).joinToString(", ")} and ${names.last()}"
    }
}

@Composable
fun GlobalCallStrip(
    currentRoomId: String?,
    onOpen: (roomId: String, roomName: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VoiceCallViewModel = hiltViewModel(),
) {
    val call by viewModel.state.collectAsStateWithLifecycle()
    val roomId = call.roomId ?: return
    if (roomId == currentRoomId) return
    val name = call.roomName ?: "Voice call"

    Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onOpen(roomId, name) }
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Headphones,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (call.connecting) "Connecting…" else withYou(call),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = viewModel::toggleMute) {
                Icon(
                    imageVector = if (call.muted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                    contentDescription = if (call.muted) "Unmute" else "Mute",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            IconButton(onClick = viewModel::leave) {
                Icon(
                    imageVector = Icons.Outlined.CallEnd,
                    contentDescription = "Leave call",
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
