package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.ui.theme.ButtonShape

/**
 * Blocking, on the profile of the person being blocked.
 *
 * The canonical place to act on somebody. Never shown on your own profile —
 * blocking yourself would quietly hide your own messages from you, and the
 * server refuses it outright.
 *
 * The copy carries most of the weight here, because a block is easy to
 * misunderstand in both directions: it is not a report (it reaches no
 * moderator), it does not remove them from anything, and they are never told.
 */
@Composable
internal fun BlockSection(
    displayName: String,
    blocked: Boolean,
    busy: Boolean,
    error: String?,
    onSetBlocked: (Boolean) -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (blocked) {
            Text(
                text = "You've blocked $displayName. Their messages show as " +
                    "\"Blocked message\", and they can't reach you.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedButton(shape = ButtonShape, onClick = { onSetBlocked(false) }, enabled = !busy) {
                Text(if (busy) "Working…" else "Unblock")
            }
        } else {
            OutlinedButton(shape = ButtonShape, onClick = { confirming = true }, enabled = !busy) {
                Text("Block $displayName")
            }
            Text(
                text = "Hides their messages and reactions from you, and stops them starting a " +
                    "conversation with you. They aren't told, and they aren't removed from any " +
                    "channel — that's a moderator's call, not yours.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }

    // Confirmed rather than done on the first tap: it is reversible, but a
    // mis-tap that silently starts hiding a colleague is a confusing thing to
    // debug from the inside.
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Block this member?") },
            text = {
                Text(
                    "You won't see messages, reactions or mentions from $displayName, and they " +
                        "won't be able to start a conversation with you.\n\n" +
                        "They aren't notified, and they'll still see what you post in shared " +
                        "channels. If they're breaking the rules, report them instead — that " +
                        "reaches a moderator.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onSetBlocked(true)
                }) { Text("Block") }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Cancel") }
            },
        )
    }
}
