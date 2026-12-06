package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.chat.roomTitle
import com.fabledsword.roundtable.share.SharedContent

/**
 * "Share to…": shown over the app while something shared from another app is
 * waiting for a conversation. Picking one opens it with the share in the
 * composer, unsent; closing the sheet drops the share.
 *
 * The rooms, the filter and the rows are the forward sheet's: both answer
 * "which of your conversations should this go to".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PendingShare(
    onOpen: (roomId: String, title: String) -> Unit,
    share: ShareViewModel = hiltViewModel(),
) {
    val pending by share.inbox.pending.collectAsStateWithLifecycle()
    val content = pending ?: return
    val rooms: ForwardViewModel = hiltViewModel()
    // This sits outside any one screen, so the model lives as long as the app
    // does: read the rooms afresh for each share rather than once.
    LaunchedEffect(content) { rooms.load() }
    ModalBottomSheet(onDismissRequest = share.inbox::dismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text(
                text = "Share to…",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Text(
                text = describe(content),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = PREVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            OutlinedTextField(
                value = rooms.filter,
                onValueChange = rooms::onFilterChange,
                label = { Text("Filter by name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            rooms.state.error?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            ForwardTargets(
                rooms = rooms.matches(),
                loading = rooms.state.loading,
                selfId = rooms.selfId,
                baseUrl = rooms.baseUrl,
                onPick = { room ->
                    share.inbox.deliver(room.id)
                    onOpen(room.id, roomTitle(room, rooms.selfId))
                },
            )
        }
    }
}

/** What is being shared, in a line or two, so the choice is not made blind. */
private fun describe(content: SharedContent): String {
    val attachment = when {
        content.uri == null -> null
        content.isImage -> "A picture"
        else -> "A file"
    }
    return listOfNotNull(attachment, content.text).joinToString("\n")
}

private const val PREVIEW_LINES = 3
