package com.fabledsword.roundtable.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.SearchMessage
import com.fabledsword.roundtable.util.eventDayLabel
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow

/** Plain-text one-liner from rendered HTML, for a search-result subtitle. */
private fun snippet(html: String): String =
    html.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()

@Composable
internal fun SearchSectionHeader(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** The tail of a capped quick-results section: opens the full paginated list. */
@Composable
internal fun SeeAllRow(onClick: () -> Unit) {
    Text(
        text = "See all →",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun ResultRow(
    onClick: () -> Unit,
    title: String,
    subtitle: String?,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LeadingDisc(
    icon: ImageVector? = null,
    imageUrl: String? = null,
    initial: Char? = null,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        when {
            imageUrl != null -> AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            icon != null -> Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Text(
                text = initial?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PostResultRow(post: Post, onOpen: () -> Unit) {
    ResultRow(
        onClick = onOpen,
        title = post.author?.displayName?.takeIf { it.isNotBlank() } ?: "Post",
        subtitle = snippet(post.bodyHtml),
        leading = { LeadingDisc(icon = Icons.Outlined.Article) },
    )
}

@Composable
internal fun PersonResultRow(person: Author, baseUrl: String?, onOpen: () -> Unit) {
    ResultRow(
        onClick = onOpen,
        title = person.displayName.takeIf { it.isNotBlank() } ?: "@${person.handle}",
        subtitle = "@${person.handle}",
        leading = {
            LeadingDisc(
                imageUrl = mediaUrl(baseUrl, person.avatarPath),
                initial = person.displayName.trim().firstOrNull(),
            )
        },
    )
}

@Composable
internal fun GroupResultRow(group: Group, onOpen: () -> Unit) {
    val count = group.memberCount
    val privacy = if (group.visibility == "private") "Private · " else ""
    ResultRow(
        onClick = onOpen,
        title = group.name,
        subtitle = "$privacy$count member${if (count == 1) "" else "s"}",
        leading = { LeadingDisc(icon = Icons.Outlined.Groups) },
    )
}

@Composable
internal fun EventResultRow(event: EventSummary, onOpen: () -> Unit) {
    val whenLabel = eventDayLabel(event.startsAt, event.allDay).takeIf { it.isNotBlank() }
    val loc = event.location?.takeIf { it.isNotBlank() }
    ResultRow(
        onClick = onOpen,
        title = event.title,
        subtitle = listOfNotNull(whenLabel, loc).joinToString(" · "),
        leading = { LeadingDisc(icon = Icons.Outlined.Event) },
    )
}

@Composable
internal fun MessageResultRow(message: SearchMessage, onOpen: () -> Unit) {
    val place = message.room.name?.takeIf { it.isNotBlank() }
        ?: message.author?.displayName?.takeIf { it.isNotBlank() }
        ?: "Direct message"
    // A reply opens its post rather than the channel, so the row says so.
    val title = if (message.threadPostId != null) "$place · reply on a post" else place
    val who = message.author?.displayName?.takeIf { it.isNotBlank() }
    val time = relativeTime(message.createdAt, rememberNow()).takeIf { it.isNotEmpty() }
    val body = snippet(message.bodyHtml).takeIf { it.isNotBlank() }
    val subtitle = listOfNotNull(who, time, body).joinToString(" · ")
    ResultRow(
        onClick = onOpen,
        title = title,
        subtitle = subtitle.takeIf { it.isNotBlank() },
        leading = { LeadingDisc(icon = Icons.AutoMirrored.Outlined.Chat) },
    )
}
