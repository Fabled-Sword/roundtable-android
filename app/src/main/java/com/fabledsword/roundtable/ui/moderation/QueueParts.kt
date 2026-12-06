package com.fabledsword.roundtable.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow

/*
 * The furniture every moderation queue shares.
 *
 * Three queues that look alike but decide different things — sharing the parts
 * they genuinely have in common keeps them looking like one surface, while
 * their ACTIONS stay in their own files where the differences are visible.
 */

/** Why the last act didn't take, with a way to acknowledge it. Inline rather
 *  than a snackbar: a moderator needs to still be able to read it while working
 *  out what to do about the row it refers to. */
@Composable
internal fun QueueError(message: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onDismiss) { Text("OK") }
    }
}

/** Open vs already-settled. Two chips rather than a switch, because neither is
 *  the "off" state of the other. */
@Composable
internal fun QueueScope(showingOpen: Boolean, settledLabel: String, onSelect: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = showingOpen,
            onClick = { onSelect(true) },
            label = { Text("Waiting") },
        )
        FilterChip(
            selected = !showingOpen,
            onClick = { onSelect(false) },
            label = { Text(settledLabel) },
        )
    }
}

/** Who, and when — the line every queue row opens with. */
@Composable
internal fun QueueByline(who: Author?, at: String, prefix: String = "") {
    val name = who?.displayName?.takeIf { it.isNotBlank() } ?: who?.handle ?: "Somebody"
    val now = rememberNow()
    Text(
        text = listOf(prefix, name).filter { it.isNotBlank() }.joinToString(" ") +
            " · " + relativeTime(at, now),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What the viewer is not allowed to see, said once. Shown INSTEAD of an empty
 *  queue, because "nothing here" and "not for you" are different facts and
 *  showing the first for the second is a lie a moderator would act on. */
@Composable
internal fun QueueForbidden(what: String) {
    Text(
        text = "You don't have permission to review $what.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(32.dp),
    )
}
