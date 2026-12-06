package com.fabledsword.roundtable.ui.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.SoundClip
import com.fabledsword.roundtable.soundboard.SoundboardRepository.Companion.PERSONAL
import com.fabledsword.roundtable.soundboard.SoundboardRepository.Companion.SHARED

/**
 * The soundboard, under the call bar.
 *
 * A row rather than a grid: this sits inside a chat screen where vertical space
 * is the conversation, and a soundboard that pushed messages off the screen
 * would be paid for by everyone including the people never touching it.
 *
 * Mirrors the web's SoundboardPanel.vue.
 */
@Composable
fun SoundboardPanel(
    roomId: String,
    modifier: Modifier = Modifier,
    viewModel: SoundboardViewModel = hiltViewModel(),
) {
    LaunchedEffect(roomId) { viewModel.start(roomId) }
    val state = viewModel.state
    val pick = rememberClipPicker { uri, name -> viewModel.add(uri, name) }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = state.board == PERSONAL,
                onClick = { viewModel.selectBoard(PERSONAL) },
                label = { Text("Yours") },
            )
            FilterChip(
                selected = state.board == SHARED,
                onClick = { viewModel.selectBoard(SHARED) },
                label = { Text("Shared") },
            )
            if (state.canEdit) {
                TextButton(onClick = pick, enabled = !state.busy) {
                    Text(if (state.busy) "Adding…" else "Add")
                }
            }
        }

        state.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        FiredAttribution(state.fired)

        if (state.clips.isEmpty() && !state.loading) {
            Text(
                text = emptyCopy(state.board),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.clips, key = { it.id }) { clip ->
                ClipChip(
                    clip = clip,
                    canRemove = state.canEdit,
                    onPlay = { viewModel.play(clip) },
                    onRemove = { viewModel.remove(clip) },
                )
            }
        }
    }
}

/** Who fired what, exactly while it sounds — each entry is removed the moment
 *  its clip ends. Mirrors the web's call-bar chip. */
@Composable
private fun FiredAttribution(fired: List<FiredClip>) {
    fired.forEach { entry ->
        Text(
            text = "🔊 ${entry.by} — ${entry.label}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tap to fire, long-press to remove. A visible ✕ on every clip would compete
 *  with the thing you actually came to press, on a target already only a finger
 *  wide. */
@Composable
private fun ClipChip(
    clip: SoundClip,
    canRemove: Boolean,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    AssistChip(
        onClick = onPlay,
        label = { Text(clip.label.ifBlank { "Clip" }) },
        trailingIcon = {
            if (canRemove) {
                TextButton(onClick = onRemove) { Text("✕", style = MaterialTheme.typography.labelSmall) }
            }
        },
    )
}

private fun emptyCopy(board: String): String = if (board == SHARED) {
    "Nothing on the shared board yet."
} else {
    "No clips yet. Add one and it's yours alone."
}

/** An audio picker, not the photo picker: `PickVisualMedia` offers images and
 *  video, which is exactly the wrong menu here. */
@Composable
private fun rememberClipPicker(onPicked: (Uri, String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            // Named from the last path segment, which is the filename in
            // practice — what people actually call their clips.
            val name = it.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')
            onPicked(it, name?.takeIf { n -> n.isNotBlank() } ?: "Clip")
        }
    }
    return { launcher.launch("audio/*") }
}
