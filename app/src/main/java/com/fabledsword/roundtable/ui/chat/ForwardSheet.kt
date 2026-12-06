package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.chat.roomTitle
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.mediaUrl

/**
 * Choose where a message goes.
 *
 * A sheet rather than a screen: forwarding is done in passing, and pushing a
 * destination onto the back stack would make the reader navigate their way home
 * afterwards. Dismissing it leaves the room exactly as they left it.
 *
 * The list is every room the VIEWER is in, which is also the whole of the access
 * story: forwarding is the authorisation, so the people
 * at the destination read the quotation whether or not they could see where it
 * came from — the same bargain as forwarding an email.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ForwardSheet(
    message: ChatMessage,
    onSent: (roomTitle: String) -> Unit,
    onDismiss: () -> Unit,
    viewModel: ForwardViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text(
                text = "Forward to…",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            // What is being forwarded, shown while choosing: picking a home for a
            // quotation you can no longer see is guesswork.
            Text(
                text = htmlToPlainText(message.bodyHtml).ifBlank { "(no text)" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = QUOTE_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            OutlinedTextField(
                value = viewModel.filter,
                onValueChange = viewModel::onFilterChange,
                label = { Text("Filter by name") },
                singleLine = true,
                enabled = !state.sending,
                modifier = Modifier.fillMaxWidth(),
            )
            state.error?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            ForwardTargets(
                rooms = viewModel.matches(),
                loading = state.loading,
                selfId = viewModel.selfId,
                baseUrl = viewModel.baseUrl,
                onPick = { room -> viewModel.forward(message.id, room) { onSent(it); onDismiss() } },
            )
        }
    }
}

@Composable
internal fun ForwardTargets(
    rooms: List<ChatRoom>,
    loading: Boolean,
    selfId: String?,
    baseUrl: String?,
    onPick: (ChatRoom) -> Unit,
) {
    if (loading) {
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        ) {
            CircularProgressIndicator()
        }
        return
    }
    if (rooms.isEmpty()) {
        Text(
            text = "No conversation by that name.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = LIST_MAX_HEIGHT.dp).padding(top = 8.dp)) {
        items(rooms, key = { it.id }) { room ->
            val title = roomTitle(room, selfId)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(room) }
                    .padding(vertical = 12.dp),
            ) {
                RoomAvatar(
                    url = mediaUrl(baseUrl, faceOf(room, selfId)),
                    isPerson = room.kind == "dm",
                )
                Text(text = title, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            }
        }
    }
}

/** The other person's picture, for a DM. A channel is a place and has no face. */
private fun faceOf(room: ChatRoom, selfId: String?): String? =
    room.members.takeIf { room.kind == "dm" }?.firstOrNull { it.id != selfId }?.avatarPath

private const val QUOTE_LINES = 3
private const val LIST_MAX_HEIGHT = 320
