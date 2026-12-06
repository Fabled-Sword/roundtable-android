package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.ContentVersion
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow

/**
 * Every version of a post or message, oldest first, with the live one marked.
 *
 * Mirrors the web's EditHistoryDialog.vue. The point is accountability rather
 * than archaeology: an edited title should be checkable by anyone who read the
 * old one, which is why the "edited" marker is the way in.
 */
@Composable
fun EditHistoryDialog(
    targetType: String,
    targetId: String,
    onDismiss: () -> Unit,
    viewModel: EditHistoryViewModel = hiltViewModel(),
) {
    LaunchedEffect(targetType, targetId) { viewModel.load(targetType, targetId) }
    val state = viewModel.state
    val error = state.error
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit history") },
        text = {
            when {
                state.loading -> Text("Loading…")
                error != null -> Text(error)
                // Always at least one entry — the live body — so one means
                // never edited, not "nothing recorded".
                state.versions.size <= 1 -> Text("No earlier versions.")
                else -> VersionList(state.versions)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun VersionList(versions: List<ContentVersion>) {
    LazyColumn(
        modifier = Modifier.heightIn(max = LIST_MAX_HEIGHT.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(versions) { version -> VersionRow(version) }
    }
}

@Composable
private fun VersionRow(version: ContentVersion) {
    val now = rememberNow()
    Surface(
        color = if (version.current) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = version.author?.displayName?.takeIf { it.isNotBlank() } ?: "unknown",
                    style = MaterialTheme.typography.labelMedium,
                )
                version.at?.let { at ->
                    Text(
                        text = relativeTime(at, now),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (version.current) {
                    Text(
                        text = "current",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            // Flattened to text rather than rendered: a version row is for
            // comparing what changed, and a promotion's body is one line of
            // title anyway.
            Text(text = htmlToPlainText(version.bodyHtml), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private const val LIST_MAX_HEIGHT = 320
