package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.util.mediaUrl

/**
 * Who reacted, on a long press of the chip.
 *
 * A count says how many and never who, and who is the half that decides whether
 * a reader cares. The web answers this on hover; a phone has no hover, and a
 * TAP already means "add or remove my own reaction" — so the list goes on the
 * long press, which is how this app already reaches a message's other actions.
 *
 * Oldest first, as the server orders them: the first person to react is the
 * interesting one, since they are who everybody after them agreed with.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReactorsSheet(
    targetType: String,
    targetId: String,
    emoji: String,
    onDismiss: () -> Unit,
    viewModel: ReactorsViewModel = hiltViewModel(),
) {
    // Keyed on all three: the same sheet is reused for the next chip pressed,
    // and without this it would show the last one's people.
    LaunchedEffect(targetType, targetId, emoji) { viewModel.load(targetType, targetId, emoji) }
    val state = viewModel.state
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                EmojiToken(token = emoji, color = MaterialTheme.colorScheme.onSurface)
                Text(text = "Reacted", style = MaterialTheme.typography.titleMedium)
            }
            ReactorsBody(state = state, baseUrl = viewModel.baseUrl)
        }
    }
}

@Composable
private fun ReactorsBody(state: ReactorsUiState, baseUrl: String?) {
    val problem = state.error
    when {
        state.loading -> Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        ) {
            CircularProgressIndicator()
        }
        problem != null -> Text(
            text = problem,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        // Not impossible: the last person can take theirs back between the press
        // and the answer, and somebody blocked is dropped from this list without
        // being dropped from the count the reader just pressed.
        state.people.isEmpty() -> Text(
            text = "Nobody, now.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        else -> LazyColumn(modifier = Modifier.heightIn(max = LIST_MAX_HEIGHT.dp)) {
            items(state.people, key = { it.id }) { person ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                ) {
                    ReactorAvatar(
                        url = mediaUrl(baseUrl, person.avatarPath),
                        initial = person.displayName.firstOrNull(),
                    )
                    Text(
                        text = person.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Drawn here rather than borrowed: the app's other avatars are `internal` to
 *  the screens they belong to, and ui/common reaching into ui/chat for one
 *  would point the dependency the wrong way round. */
@Composable
private fun ReactorAvatar(url: String?, initial: Char?) {
    Box(
        modifier = Modifier
            .size(AVATAR)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(text = initial?.uppercase() ?: "?", style = MaterialTheme.typography.titleSmall)
        }
    }
}

private val AVATAR = 32.dp
private const val LIST_MAX_HEIGHT = 360
