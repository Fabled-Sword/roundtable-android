package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fabledsword.roundtable.models.wire.GroupMember
import com.fabledsword.roundtable.ui.common.ConfirmDialog

/**
 * What can be done TO a member of a space, and the one confirmation that needs
 * one.
 *
 * Its own file because GroupDetailScreen is at detekt's eleven-function ceiling
 * for a file and MemberRow was about to cross the sixty-line one — but the line
 * it splits on was already there: everything here is about acting on somebody
 * else's membership, which is a different job from drawing the space.
 */

/**
 * The trailing control on a member's row.
 *
 * One overflow rather than up to two text buttons on a phone-width row — and
 * the two are not always both there. An instance admin may hand a space on
 * without owning it (the only way to unstick one whose owner is suspended or
 * gone) and may NOT remove anybody: that stays the owner's.
 */
@Composable
internal fun GroupMemberActions(
    member: GroupMember,
    canRemove: Boolean,
    canMakeOwner: Boolean,
    onRemove: () -> Unit,
    onMakeOwner: () -> Unit,
) {
    var menuOpen by remember(member.id) { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "Manage ${member.displayName}")
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            if (canMakeOwner) {
                DropdownMenuItem(
                    text = { Text("Make owner") },
                    onClick = {
                        menuOpen = false
                        onMakeOwner()
                    },
                )
            }
            if (canRemove) {
                DropdownMenuItem(
                    text = { Text("Remove", color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onRemove()
                    },
                )
            }
        }
    }
}

/**
 * Handing the space on, confirmed.
 *
 * Ownership is the one thing on that screen which cannot be undone from it:
 * hand it on and the control that would hand it back belongs to somebody else.
 * So this says what is MOVING, not just who to — and the cost differs by who is
 * asking, because an owner giving it up and an admin taking it away are not the
 * same act.
 */
@Composable
internal fun TransferOwnerDialog(
    member: GroupMember,
    viewerIsOwner: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cost = if (viewerIsOwner) {
        "You stay a member, and you can't take it back yourself — only the new owner can hand it on again."
    } else {
        "The current owner becomes an ordinary member, and they'll be told you moved it."
    }
    ConfirmDialog(
        title = "Make ${member.displayName} the owner?",
        body = "They get everything an owner has: the space's name and settings, its channels, " +
            "who's let in, and the power to delete it.\n\n" + cost,
        confirmLabel = "Make owner",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
