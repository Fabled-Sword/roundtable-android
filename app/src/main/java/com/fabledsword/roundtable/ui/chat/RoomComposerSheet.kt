package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.ui.common.LocalEmojiRegistry

// The + drawer and what it offers. Split out of RoomComposer.kt when the draft
// attachment chip pushed that file against detekt's per-file function ceiling —
// the same reason RoomComposer.kt was itself split out of ChatRoomScreen.kt.
// The sheet is a coherent unit: it is the only thing here that appears over the
// composer rather than in it.

/**
 * The + drawer, with the closing rule applied once instead of per action.
 *
 * Split out of [RoomBottomBar] when the attachment chip pushed that past
 * detekt's method-length ceiling — and it reads better here anyway: every
 * action but one closes the sheet, so that belongs in one place rather than
 * repeated at four call sites where it can be forgotten at the fifth.
 */
@Composable
internal fun AttachSheet(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onAskPoll: () -> Unit,
    onEmoji: (String) -> Unit,
) {
    fun closing(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    ComposerActionsSheet(
        onDismiss = onDismiss,
        onPickImage = closing(onPickImage),
        onPickFile = closing(onPickFile),
        onAskPoll = closing(onAskPoll),
        // Emoji is the exception, and leaves the sheet open — people pick
        // several, and closing after each one would make a face cost three taps.
        onEmoji = onEmoji,
    )
}

/**
 * The drawer behind the composer's `+`: the things you reach for occasionally.
 *
 * Not permanent buttons in the row: they would cost the input 96dp of width it
 * needs more than they do — an attachment is a once-in-a-while act and typing
 * is the whole point of the surface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposerActionsSheet(
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onAskPoll: () -> Unit,
    onEmoji: (String) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SheetAction(Icons.Outlined.Image, "Photo", onPickImage)
                SheetAction(Icons.Outlined.AttachFile, "File", onPickFile)
                SheetAction(Icons.Outlined.Poll, "Poll", onAskPoll)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            EmojiGrid(onEmoji)
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Icon(icon, contentDescription = null)
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Emoji to drop into the draft: this instance's custom ones first, then a
 * unicode set.
 *
 * Custom emoji go in as the bare token `:shortcode:`, which is exactly what the
 * server stores and what every render path now resolves — so what you pick is
 * what you see.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiGrid(onEmoji: (String) -> Unit) {
    val custom = LocalEmojiRegistry.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Theirs before the stock set: a community's own emoji are the ones
        // worth hunting for, and they'd be buried under thirty faces otherwise.
        custom.values.sortedBy { it.shortcode }.forEach { emoji ->
            AsyncImage(
                model = emoji.url,
                contentDescription = emoji.name.ifBlank { emoji.shortcode },
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onEmoji(":${emoji.shortcode}:") }
                    .padding(8.dp)
                    .size(CUSTOM_EMOJI_SIZE),
            )
        }
        COMPOSER_EMOJI.forEach { emoji ->
            Text(
                text = emoji,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable { onEmoji(emoji) }
                    .padding(8.dp),
            )
        }
    }
}

private val CUSTOM_EMOJI_SIZE = 28.dp

// A hand-picked set, not the full unicode table: a phone sheet wants a grid you
// can scan, and the searchable set plus custom emoji is the app-wide emoji work.
private val COMPOSER_EMOJI = listOf(
    "😀", "😂", "🥲", "😊", "😍", "🤔", "😐", "🙄",
    "😴", "😭", "😡", "🥳", "😎", "🤗", "🤝", "🙏",
    "👍", "👎", "👋", "💪", "🔥", "✨", "🎉", "❤️",
    "💔", "👀", "✅", "❌", "⭐", "☕", "🍕", "🐈",
)
