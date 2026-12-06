package com.fabledsword.roundtable.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.CustomEmoji

/**
 * This instance's own emoji: what it has, and how to add one.
 *
 * The phone could already RENDER a custom emoji anywhere text appears, and after
 * the picker landed it could pick one — but there was no way to CREATE one
 * without a browser. The server has always had the
 * endpoint; nothing on the phone reached it.
 *
 * Shown only to somebody holding `manage_emoji`. The server enforces that too —
 * this is about not offering a control that could only ever be refused.
 */
@Composable
internal fun CustomEmojiSection(viewModel: CustomEmojiViewModel = hiltViewModel()) {
    if (!viewModel.canManage) return
    val emoji by viewModel.emoji.collectAsStateWithLifecycle()
    // The shortcode is typed BEFORE the image is chosen, on purpose: the picker
    // hands back a Uri and the upload starts immediately, so asking for the name
    // afterwards would mean holding a file while showing a second form.
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        uri?.let(viewModel::add)
    }
    SectionHeader("Custom emoji")
    Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = viewModel.shortcode,
                onValueChange = viewModel::onShortcodeChange,
                singleLine = true,
                label = { Text("Shortcode") },
                // What it will look like in use, so nobody has to be told the
                // colons are added for them.
                placeholder = { Text("partyblob") },
                prefix = { Text(":") },
                suffix = { Text(":") },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                enabled = viewModel.canSubmit,
            ) {
                Text(if (viewModel.busy) "Adding…" else "Choose image")
            }
        }
        viewModel.error?.let { message ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::dismissError) { Text("Dismiss") }
            }
        }
        if (emoji.isEmpty()) {
            Text(
                text = "None yet. Pick a two-to-thirty character shortcode, then an image up to 2 MB.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            EmojiInventory(
                emoji = emoji.values.sortedBy { it.shortcode },
                busy = viewModel.busy,
                onRemove = viewModel::remove,
            )
        }
    }
}

/** What this instance has, each with the way to take it back off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmojiInventory(emoji: List<CustomEmoji>, busy: Boolean, onRemove: (String) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        emoji.forEach { one ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = one.url,
                    contentDescription = one.name.ifBlank { one.shortcode },
                    modifier = Modifier.size(TILE),
                )
                Text(text = ":${one.shortcode}:", style = MaterialTheme.typography.labelMedium)
                IconButton(onClick = { onRemove(one.id) }, enabled = !busy) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        // Named, because "Remove" repeated down a row of images
                        // tells a screen reader nothing about which one.
                        contentDescription = "Remove :${one.shortcode}:",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val TILE = 28.dp
