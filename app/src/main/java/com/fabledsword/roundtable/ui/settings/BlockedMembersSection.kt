package com.fabledsword.roundtable.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.BlockedMember

/**
 * Where a block is undone.
 *
 * A member's profile is where you block them; months later you will not
 * remember who, so the list lives with the rest of your account.
 *
 * Absent entirely when nobody is blocked, rather than shown as an empty state: a
 * row reading "you haven't blocked anyone" on everybody's settings screen reads
 * as a suggestion.
 */
@Composable
internal fun BlockedMembersSection(members: List<BlockedMember>, onUnblock: (String) -> Unit) {
    if (members.isEmpty()) return
    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    SectionHeader("Blocked members")
    Text(
        text = "You don't see their messages, reactions or mentions, and they can't start a " +
            "conversation with you. They were never told, and unblocking is silent too.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
    members.forEach { member ->
        BlockedMemberRow(member = member, onUnblock = { onUnblock(member.id) })
    }
}

@Composable
private fun BlockedMemberRow(member: BlockedMember, onUnblock: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName.takeIf { it.isNotBlank() } ?: "@${member.handle}",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "@${member.handle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onUnblock) { Text("Unblock") }
    }
}
