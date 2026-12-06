package com.fabledsword.roundtable.ui.feed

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

/** Overflow (⋮) menu on a post: Rename/Delete on your own, Report on others'.
 *
 *  Rename, not Edit. A post's substance is the transcript it names, read live
 *  from the room — there is no body to rewrite here, and a wrong message gets
 *  corrected in the channel where it was said. The title is the one part the
 *  promoter wrote themselves, so it is the one part they can take back.
 */
@Composable
internal fun PostOverflowMenu(
    isOwn: Boolean,
    onReport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        // A neutral icon, not a green text button: it is chrome, and the
        // accent is kept for where you are.
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "More",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (isOwn) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    onClick = {
                        open = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    onClick = {
                        open = false
                        onDelete()
                    },
                )
            } else {
                DropdownMenuItem(
                    text = { Text("Report") },
                    onClick = {
                        open = false
                        onReport()
                    },
                )
            }
        }
    }
}
