package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.PromotedIn

/**
 * "Promoted · N replies" under a message that became part of a post: one per
 * post it is in. Replies to a post are kept on the post and never in the
 * channel, so this is the way from the channel to them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PromotedChips(promotedIn: List<PromotedIn>, onOpenPost: (postId: String) -> Unit) {
    if (promotedIn.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        promotedIn.forEach { promoted ->
            TextButton(onClick = { onOpenPost(promoted.postId) }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.CallMade,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = promotedLabel(promoted.replyCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

internal fun promotedLabel(replyCount: Int): String = when (replyCount) {
    0 -> "Promoted"
    1 -> "Promoted · 1 reply"
    else -> "Promoted · $replyCount replies"
}
