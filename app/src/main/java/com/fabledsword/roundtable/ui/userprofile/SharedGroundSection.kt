package com.fabledsword.roundtable.ui.userprofile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.SharedRoom
import com.fabledsword.roundtable.ui.common.Muted

/**
 * Where the two of you already overlap.
 *
 * The middle question a member profile answers: not who they are, and not what
 * you do about them, but the context that turns a stranger's page into somebody
 * you have already met somewhere.
 *
 * Rows go somewhere. A shared channel on somebody's profile is a place you can
 * walk into, and a list of place names that does nothing is a list of
 * disappointments.
 */
@Composable
internal fun SharedGroundSection(
    rooms: List<SharedRoom>,
    total: Int,
    loading: Boolean,
    onOpenRoom: (roomId: String, title: String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "Where you overlap",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        )
        when {
            loading -> Muted("Looking…")
            // Said plainly rather than hidden. Sharing nothing with somebody is
            // ordinary in a community with private spaces, and a section that
            // vanishes on the empty case reads as a loading bug — the reader
            // cannot tell "nowhere" from "not finished yet".
            rooms.isEmpty() -> Muted("You're not in any of the same channels.")
            else -> {
                rooms.forEach { room -> SharedRoomRow(room, onOpenRoom) }
                val more = total - rooms.size
                if (more > 0) {
                    Muted("and $more more shared ${if (more == 1) "channel" else "channels"}")
                }
            }
        }
    }
}

@Composable
private fun SharedRoomRow(room: SharedRoom, onOpenRoom: (String, String) -> Unit) {
    val title = room.name.orEmpty().ifBlank { "Untitled" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenRoom(room.id, title) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "#$title",
            style = MaterialTheme.typography.bodyMedium,
        )
        // The space, where there is one: several spaces will each have a
        // `general`, and "# general" alone does not say which community the two
        // of you are in together.
        room.group?.name?.takeIf { it.isNotBlank() }?.let { space ->
            Text(
                text = space,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
