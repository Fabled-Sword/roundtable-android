package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.MentionItem
import com.fabledsword.roundtable.util.colorFromHex

/**
 * What `@…` might mean, offered above the composer as it is typed.
 *
 * **This existing is the point.** A member only learns they can mention a role
 * — or anyone — by being shown that they can; the app had no picker at all, so
 * typing `@` did nothing and the feature was invisible from the phone.
 *
 * Sits above the field rather than over the transcript: the keyboard owns the
 * bottom of the screen and the list has to be between the two, or it opens
 * under a thumb.
 */
@Composable
internal fun MentionPicker(
    items: List<MentionItem>,
    onPick: (MentionItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Capped rather than scrolled to fill: a list that grows to the top
            // of the screen buries the message being written.
            LazyColumn(modifier = Modifier.heightIn(max = PICKER_MAX_HEIGHT)) {
                items(items, key = { "${it.type}:${it.id}" }) { item ->
                    MentionRow(item = item, onPick = { onPick(item) })
                }
            }
        }
    }
}

@Composable
private fun MentionRow(item: MentionItem, onPick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (item.isRole) {
            // A role has to read as a role, or the first person to meet one in
            // the list assumes it's a member with an odd name and pings them by
            // mistake. Its own colour, and the word, are the whole distinction.
            Text(
                text = "@${item.label}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colorFromHex(item.color) ?: MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "role",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = item.label.ifBlank { "@${item.handle.orEmpty()}" },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "@${item.handle.orEmpty()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val PICKER_MAX_HEIGHT = 220.dp
