package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.chat.NotifyLevel
import com.fabledsword.roundtable.models.wire.ChatRoom

/**
 * What you can do to a room from the list, in a sheet from the bottom.
 *
 * It was a `DropdownMenu`, which anchors to the row it hangs from — and a row is
 * the screen's full width, so the menu always opened against the left edge
 * whatever you pressed, as a column of bare words. A message's long-press already
 * opens a sheet; a room's now does the same, so the two gestures in the same
 * app answer the same way.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomOptionsSheet(
    room: ChatRoom,
    title: String,
    actions: RoomActions,
    onDismiss: () -> Unit,
) {
    // Every row closes the sheet first: each one is a whole decision, and a
    // sheet left open over a list that just changed under it reads as stuck.
    fun act(then: () -> Unit): () -> Unit = {
        onDismiss()
        then()
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            RoomSheetHeader(title = title, groupName = room.groupName)
            // The way from the list to the group's own page — where its channels
            // are added and where you leave it. A space folded to one row has no
            // heading to tap, so without this there was no path there at all.
            room.groupId?.let { groupId ->
                RoomSheetRow(Icons.Outlined.Groups, "Open group", onClick = act { actions.onOpenGroup(groupId) })
            }
            RoomSheetRow(
                Icons.Outlined.PushPin,
                if (room.pinned) "Unpin" else "Pin",
                onClick = act { actions.onPin(room) },
            )
            if (room.pinned) {
                RoomSheetRow(Icons.Outlined.ArrowUpward, "Move up", onClick = act { actions.onMoveUp(room) })
                RoomSheetRow(Icons.Outlined.ArrowDownward, "Move down", onClick = act { actions.onMoveDown(room) })
            }
            RoomSheetDivider()
            NotifyChoices(
                current = room.notifyLevel,
                onPick = { level ->
                    onDismiss()
                    actions.onNotifyLevel(room, level)
                },
            )
            // You leave what you joined. A space's channel came with the
            // space and an auto-join room came with the community, so neither is
            // left here — their exit is the level above, or leaving the group.
            if (!room.autoJoin && room.groupId == null) {
                RoomSheetDivider()
                RoomSheetRow(
                    Icons.AutoMirrored.Outlined.Logout,
                    "Leave",
                    accent = MaterialTheme.colorScheme.error,
                    onClick = act { actions.onLeave(room) },
                )
            }
        }
    }
}

/** Which room this is. A folded space's row wears the group's name and picture,
 *  so the sheet names the group too — otherwise "The Homies" over "Open group"
 *  leaves it unclear whether you are holding the channel or the group. */
@Composable
private fun RoomSheetHeader(title: String, groupName: String?) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (groupName != null && !groupName.equals(title.trim(), ignoreCase = true)) {
            Text(
                text = "in $groupName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * How loud the room may be, as three choices with the current one ticked.
 *
 * The tick and its label take the accent because the accent means "you are
 * here" (design system 5) — which is exactly what the current level is. The old
 * menu said it with a "• " typed in front of the label.
 */
@Composable
private fun NotifyChoices(current: String, onPick: (String) -> Unit) {
    Text(
        text = "Notify me about",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
    )
    NotifyLevel.CHOICES.forEach { (value, label) ->
        val chosen = value == current
        RoomSheetRow(
            icon = notifyIcon(value),
            label = label,
            accent = if (chosen) MaterialTheme.colorScheme.primary else null,
            chosen = chosen,
            onClick = { onPick(value) },
        )
    }
}

private fun notifyIcon(level: String): ImageVector = when (level) {
    NotifyLevel.ALL -> Icons.Outlined.Notifications
    NotifyLevel.MENTIONS -> Icons.Outlined.AlternateEmail
    else -> Icons.Outlined.NotificationsOff
}

/** One full-width row: a glyph, its words, and a tick when it is the current
 *  choice. Full width for the same reason as [MessageSheetAction] — a sheet is
 *  reached with a thumb. */
@Composable
private fun RoomSheetRow(
    icon: ImageVector,
    label: String,
    // Null for an ordinary row. The one row that carries a colour — the chosen
    // level, or Leave — is the one the eye should land on.
    accent: Color? = null,
    chosen: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(SHEET_GLYPH),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = accent ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (chosen) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Current",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(SHEET_GLYPH),
            )
        }
    }
}

@Composable
private fun RoomSheetDivider() {
    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

private val SHEET_GLYPH = 22.dp
