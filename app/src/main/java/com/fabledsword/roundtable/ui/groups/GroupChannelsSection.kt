package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupChannel

/**
 * A space's channels, and — for its owner — the shape of the space itself.
 *
 * The phone listed channels and stopped there: adding, renaming or removing one
 * meant a browser, even though the server has had all three since spaces existed.
 *
 * The owner's controls are behind a LONG PRESS, matching the room rail's own
 * context menu rather than hanging a ⋮ off every row — the same judgement that
 * just took one off every message. Adding is the exception and stays a visible
 * word, because a long press on a header is not a gesture anybody guesses.
 */
internal fun LazyListScope.channelsSection(
    group: Group,
    viewModel: GroupChannelsViewModel,
    onOpen: (GroupChannel) -> Unit,
    onChanged: () -> Unit,
) {
    val canManage = group.role == "owner"
    item(key = "channels-header") {
        ChannelsHeader(canManage = canManage, busy = viewModel.busy, onAdd = viewModel::startAdd)
    }
    itemsIndexed(group.channels, key = { _, channel -> channel.id }) { index, channel ->
        ChannelRow(
            channel = channel,
            canManage = canManage,
            // Where it sits, so the menu can grey out the move that would do
            // nothing rather than offering it and refusing.
            first = index == 0,
            last = index == group.channels.lastIndex,
            onClick = { onOpen(channel) },
            onRename = { viewModel.startRename(channel) },
            onDelete = { viewModel.startDelete(channel) },
            onMove = { delta -> viewModel.move(channel.id, group.channels, delta) { onChanged() } },
        )
    }
    viewModel.error?.let { message ->
        item(key = "channels-error") { ChannelError(message, onDismiss = viewModel::dismissError) }
    }
}

/** Why a change didn't take, in the list it was made in. Inline rather than a
 *  snackbar: "this space is at its channel limit" is about the thing being
 *  looked at, and it should still be readable a moment later. */
@Composable
private fun ChannelError(message: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) { Text("Dismiss") }
    }
}

@Composable
private fun ChannelsHeader(canManage: Boolean, busy: Boolean, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = "Channels", style = MaterialTheme.typography.titleSmall)
        if (canManage) {
            TextButton(onClick = onAdd, enabled = !busy) { Text("Add") }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelRow(
    channel: GroupChannel,
    canManage: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
) {
    var menuOpen by remember(channel.id) { mutableStateOf(false) }
    Box {
        Text(
            text = "#" + (channel.name ?: "channel"),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (canManage) {
                        Modifier.combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                    } else {
                        Modifier.clickable(onClick = onClick)
                    },
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            // Arranging lives in the menu the owner already has, rather than as
            // two arrows hanging off every row — the same judgement that kept a
            // ⋮ off them. The web draws buttons because it has no menu here;
            // this does, and a control nobody sees until they need it costs the
            // other ninety-nine views of this list nothing.
            DropdownMenuItem(
                text = { Text("Move up") },
                enabled = !first,
                onClick = {
                    menuOpen = false
                    onMove(-1)
                },
            )
            DropdownMenuItem(
                text = { Text("Move down") },
                enabled = !last,
                onClick = {
                    menuOpen = false
                    onMove(1)
                },
            )
            DropdownMenuItem(
                text = { Text("Rename") },
                onClick = {
                    menuOpen = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                onClick = {
                    menuOpen = false
                    onDelete()
                },
            )
        }
    }
}

/**
 * Whichever dialog the owner has open, or nothing.
 *
 * One place that reads [GroupChannelsViewModel.editing], so the three cases
 * cannot drift into three different ideas of what a channel name may be. Every
 * confirmed change reloads the space through [onChanged] — the channel list
 * belongs to GroupDetailViewModel, and a second copy here would be a second
 * answer to what channels exist.
 */
@Composable
internal fun ChannelDialogs(viewModel: GroupChannelsViewModel, onChanged: () -> Unit) {
    when (val editing = viewModel.editing) {
        null -> Unit
        is ChannelEdit.Adding -> ChannelNameDialog(
            title = "Add a channel",
            initial = "",
            confirmLabel = "Add",
            onConfirm = { name -> viewModel.add(name, onChanged) },
            onDismiss = viewModel::cancel,
        )
        is ChannelEdit.Renaming -> ChannelNameDialog(
            title = "Rename channel",
            initial = editing.channel.name.orEmpty(),
            confirmLabel = "Save",
            onConfirm = { name -> viewModel.rename(editing.channel.id, name, onChanged) },
            onDismiss = viewModel::cancel,
        )
        is ChannelEdit.Deleting -> DeleteChannelDialog(
            name = editing.channel.name.orEmpty(),
            onConfirm = { viewModel.remove(editing.channel.id, onChanged) },
            onDismiss = viewModel::cancel,
        )
    }
}

/**
 * Naming a channel, for both adding and renaming.
 *
 * One dialog for both because they ask the identical question, and two would be
 * two places for the name rules to drift apart.
 */
@Composable
internal fun ChannelNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(CHANNEL_NAME_MAX) },
                singleLine = true,
                label = { Text("Name") },
                prefix = { Text("#") },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = name.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Deleting takes the channel's MESSAGES with it, so it asks first. Renaming
 *  does not, and does not. */
@Composable
internal fun DeleteChannelDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete #$name?") },
        text = { Text("Everything said in it goes too. This can't be undone.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The server's own cap (`CHANNEL_NAME_MAX` in groups/routes.py). Kept here so
 *  the field stops at the limit rather than the request coming back 400. */
private const val CHANNEL_NAME_MAX = 60
