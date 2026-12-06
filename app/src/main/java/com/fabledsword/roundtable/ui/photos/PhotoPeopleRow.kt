package com.fabledsword.roundtable.ui.photos

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.PhotoPerson

/**
 * Who's in this photo, under the picture.
 *
 * Never called a tag in anything visible: `tags` already means the purpose
 * labels on threads, and this names a PERSON. The row shows for anyone who can
 * see the photo — a profile gallery, a channel's — because the rule is the same
 * either way: see the picture, see and add to who's in it.
 *
 * Mirrors the web's PhotoPeople.vue.
 */
@Composable
fun PhotoPeopleRow(
    assetId: String,
    onLeft: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PhotoPeopleViewModel = hiltViewModel(),
) {
    LaunchedEffect(assetId) { viewModel.start(assetId) }
    val state = viewModel.state
    var confirming by remember { mutableStateOf<PhotoPerson?>(null) }

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "Who's in this photo",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
        )
        if (state.people.isEmpty() && !state.loading) {
            Text(text = "Nobody yet.", color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.people.forEach { person ->
                PersonChip(person = person, onRemove = { confirming = person })
            }
            if (!state.picking) {
                AssistChip(onClick = viewModel::startPicking, label = { Text("Add someone") })
            }
        }
        if (state.picking) {
            PeoplePicker(
                query = state.query,
                candidates = state.candidates,
                onQuery = viewModel::setQuery,
                onPick = viewModel::add,
                onDismiss = viewModel::stopPicking,
            )
        }
        state.error?.let { message ->
            Text(text = message, color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
    }

    confirming?.let { person ->
        RemoveConfirm(
            person = person,
            self = person.user?.id == viewModel.currentUserId,
            onCancel = { confirming = null },
            onConfirm = {
                confirming = null
                viewModel.remove(person, onLeft)
            },
        )
    }
}

/** One person, removable or not.
 *
 *  Two shapes rather than one disabled chip: a name you can't remove is not an
 *  *unavailable* control, it's simply a fact about the picture, and greying it
 *  out would read as something broken. Only where the server said this viewer
 *  may remove them — the person themselves, the photo's owner, or a moderator —
 *  does it become a control at all. */
@Composable
private fun PersonChip(person: PhotoPerson, onRemove: () -> Unit) {
    val name = person.user?.displayName?.takeIf { it.isNotBlank() } ?: "Someone"
    if (person.canRemove) {
        InputChip(
            selected = false,
            onClick = onRemove,
            label = { ChipLabel(name) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Take $name out of this photo",
                )
            },
        )
    } else {
        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) {
            ChipLabel(name, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** A name, bounded and ellipsised.
 *
 *  Learned the hard way on another Fabled project: an unbounded
 *  chip label grows past its container and pushes the remove control out of
 *  reach, so the one entry a person most wants to delete is the one they can't.
 *  The name shrinks first; the ✕ stays put. */
@Composable
private fun ChipLabel(name: String, modifier: Modifier = Modifier) {
    Text(
        text = name,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.widthIn(max = CHIP_LABEL_MAX.dp),
    )
}

/** The picker. Every name in it came from the server's candidates endpoint,
 *  which lists only people who can already see this photo — a picker offering
 *  the whole directory and failing on submit would report private-room
 *  membership one name at a time. */
@Composable
private fun PeoplePicker(
    query: String,
    candidates: List<Author>,
    onQuery: (String) -> Unit,
    onPick: (Author) -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQuery,
                    modifier = Modifier.weight(1f),
                    label = { Text("Search members") },
                    singleLine = true,
                )
                TextButton(onClick = onDismiss) { Text("Done") }
            }
            if (candidates.isEmpty()) {
                Text(
                    text = if (query.isBlank()) "Nobody left to add." else "No matches.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Bounded and scrollable: the picker sits over the photo, and a list
            // that grew with the result count would swallow the picture.
            LazyColumn(modifier = Modifier.heightIn(max = PICKER_MAX_HEIGHT.dp)) {
                items(candidates, key = { it.id }) { candidate ->
                    TextButton(
                        onClick = { onPick(candidate) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${candidate.displayName} @${candidate.handle}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/** Removal is permanent — the server tombstones the entry so nobody can put the
 *  name back, including whoever is tapping. That is the point of the feature,
 *  and the one thing that has to be said before it happens. */
@Composable
private fun RemoveConfirm(
    person: PhotoPerson,
    self: Boolean,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    val name = person.user?.displayName?.takeIf { it.isNotBlank() } ?: "them"
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (self) "Take yourself out of this photo?" else "Take $name out of this photo?") },
        text = {
            Text(
                removalWarning(self) +
                    "\n\nThe photo itself stays where it was shared. This only removes the name.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Remove") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

private const val PICKER_MAX_HEIGHT = 180
private const val CHIP_LABEL_MAX = 160
