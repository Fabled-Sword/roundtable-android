package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.ReplyStub

/**
 * The message a reply is answering, quoted above it.
 *
 * A recessed surface marked by a leading accent bar (accent used sparingly, on a
 * key moment) rather than a bare "↩" line of text.
 *
 * Shared rather than owned by the chat room: a promoted stretch of conversation
 * is mostly replies, so the stream's transcript needs exactly this treatment —
 * and the two surfaces showing the same exchange differently is worse than
 * either shape on its own.
 *
 * One tone step higher than the chat room drew it alone (`surfaceContainerHigh`
 * → `Highest`): the promoted card is itself drawn on `surfaceContainerHigh`, so
 * at the old value the quote would have vanished into the card it sits in.
 */
@Composable
fun QuotedMessage(reply: ReplyStub, modifier: Modifier = Modifier, onJump: (() -> Unit)? = null) {
    // Reset per quote, and deliberately not remembered beyond this row: an open
    // quote answers a question you just asked, it is not a setting.
    var expanded by remember(reply.id) { mutableStateOf(false) }
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable { expanded = !expanded },
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Full height rather than a fixed 20dp: expanded, the quote is as
            // tall as the message, and a stub of a bar beside six lines of text
            // reads as a rendering mistake.
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
            Text(
                text = "${reply.author?.displayName ?: "Someone"}: ${reply.excerpt}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp, bottom = 3.dp, end = 8.dp),
            )
        }
        // Leaving is one step further in than reading. Most of the time the
        // question is only "what were they replying to", which the expanded
        // quote has just answered without going anywhere.
        if (expanded && onJump != null) {
            Text(
                text = "Go to message",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onJump)
                    .padding(start = 11.dp, end = 8.dp, top = 2.dp, bottom = 5.dp),
            )
        }
    }
}
