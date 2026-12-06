package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.Composable
import com.fabledsword.roundtable.models.wire.GroupMember
import com.fabledsword.roundtable.ui.common.ConfirmDialog

/**
 * Whichever of the space's dialogs is open, or none.
 *
 * One place that answers "what is being confirmed right now", rather than three
 * blocks trailing the screen's composable. That grouping is worth having on its
 * own terms — every one of these is a change somebody has to agree to before it
 * happens — and it is also what keeps GroupDetailScreen under detekt's
 * sixty-line ceiling, which adding the ownership dialog pushed it past.
 *
 * The state itself stays in the screen: a lazy list disposes an item that
 * scrolls away, so a confirmation owned by a row would vanish when the list
 * moved underneath it.
 */
@Composable
internal fun GroupDetailDialogs(
    channels: GroupChannelsViewModel,
    pendingOwner: GroupMember?,
    pendingDelete: Boolean,
    viewerIsOwner: Boolean,
    onReload: () -> Unit,
    onTransfer: (String) -> Unit,
    onDelete: () -> Unit,
    onDismissOwner: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    // Reloading the space on a confirmed change, because the channel list
    // belongs to GroupDetailViewModel and nothing here keeps a copy.
    ChannelDialogs(viewModel = channels, onChanged = onReload)
    pendingOwner?.let { member ->
        TransferOwnerDialog(
            member = member,
            viewerIsOwner = viewerIsOwner,
            onConfirm = {
                onDismissOwner()
                onTransfer(member.id)
            },
            onDismiss = onDismissOwner,
        )
    }
    if (pendingDelete) {
        DeleteGroupDialog(
            onConfirm = {
                onDismissDelete()
                onDelete()
            },
            onDismiss = onDismissDelete,
        )
    }
}

/** Deleting a space takes its posts and its chat with it, for everyone. */
@Composable
private fun DeleteGroupDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = "Delete group?",
        body = "This deletes the group, its posts, and its chat for everyone. This can't be undone.",
        confirmLabel = "Delete",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
