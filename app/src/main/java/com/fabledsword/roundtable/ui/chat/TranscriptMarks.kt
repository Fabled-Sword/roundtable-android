package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/*
 * The things drawn BETWEEN messages, and the room they needed.
 *
 * ChatRoomScreen.kt sits at detekt's eleven functions per file, so anything new
 * had to land somewhere — but the line is honest: that file is a room and the
 * rows in it, and these are marks in the gaps. The "New" line is the third of
 * them and lives in UnreadLine.kt, with the scrolling it implies.
 */

/**
 * A break in time, said out loud.
 *
 * Drawn above the message that OPENS the new stretch, so the reader meets it on
 * the way in rather than discovering it under the last thing they read. The
 * label carries a date and a time both — see chat/MessageGroups.kt for why
 * either alone would be useless at one of the two gaps this marks.
 *
 * Deliberately quieter than [UnreadDivider]: the accent belongs to "you have
 * not read this", which is a thing to act on. A gap in time is context.
 */
@Composable
fun TimeDivider(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** History being fetched, at the far end of the transcript. */
@Composable
fun LoadingOlderRow(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}
