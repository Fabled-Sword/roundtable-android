package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Burst
import com.fabledsword.roundtable.models.wire.Highlight
import com.fabledsword.roundtable.ui.theme.glassColor

/** "While you were away" — the catch-up surface, above the stream.
 *
 *  Two things end up here and there is deliberately no third way in: a burst
 *  the engagement job noticed on its own, and a post someone responsible for
 *  its corner of the community vouched for. Vouched-for posts lead, because a
 *  person decided they were worth your time and the engine's picks are guesses
 *  by comparison.
 *
 *  Renders nothing at all when both are empty — a header over an empty box is
 *  worse than no section.
 */
@Composable
internal fun ReviewSection(
    highlights: List<Highlight>,
    bursts: List<Burst>,
    onOpenPost: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
) {
    if (highlights.isEmpty() && bursts.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "While you were away",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        highlights.forEach { highlight ->
            HighlightRow(highlight = highlight, onOpen = { onOpenPost(highlight.post.id) })
        }
        bursts.forEach { burst ->
            BurstRow(burst = burst, onOpen = { onOpenRoom(burst.roomId, burst.roomLabel) })
        }
    }
}

@Composable
private fun HighlightRow(highlight: Highlight, onOpen: () -> Unit) {
    ReviewCard(onClick = onOpen) {
        // Attribution is the point: a surface that can't say who put something
        // in front of you is the thing people distrust about feeds.
        Text(
            text = highlight.highlightedBy?.displayName?.let { "Highlighted by $it" }
                ?: "Highlighted by a moderator",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        highlight.reason?.takeIf { it.isNotBlank() }?.let { reason ->
            Text(
                text = "“$reason”",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = highlight.post.author?.displayName.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BurstRow(burst: Burst, onOpen: () -> Unit) {
    // Only tappable when the viewer is in the room — a burst is a window onto
    // a conversation, so opening it needs the same membership reading does.
    ReviewCard(onClick = if (burst.canOpen) onOpen else null) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = burst.roomLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
            if (burst.live) {
                Text(
                    text = "still going",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        // The server's own account of why this was ranked for you, verbatim.
        Text(
            text = burst.why,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        burst.anchor?.let { anchor ->
            Text(
                text = anchor.bodyHtml.stripTags(),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReviewCard(onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    val base = Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(glassColor())
    Column(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

/** Crude tag strip for a one-line preview. The full renderer is overkill for
 *  two lines of teaser, and its link handling would be dead here anyway. */
private fun String.stripTags(): String =
    replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
