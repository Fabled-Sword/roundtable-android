package com.fabledsword.roundtable.ui.chat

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.SearchField
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.mediaUrl

/** Start a new conversation: search the member directory and tap someone to open
 *  (or reuse) a DM with them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatScreen(
    onBack: () -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    viewModel: NewChatViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val baseUrl = viewModel.baseUrl
    LaunchedEffect(state.open) {
        state.open?.let { open ->
            onOpenRoom(open.roomId, open.title)
            viewModel.consumeOpen()
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("New message") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Search people",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                autoFocus = true,
            )
            state.error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            ResultsArea(state = state, baseUrl = baseUrl, onPick = viewModel::createDm)
        }
    }
}

@Composable
private fun ResultsArea(state: NewChatUiState, baseUrl: String?, onPick: (Author) -> Unit) {
    when {
        state.searching && state.results.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
        state.query.isBlank() -> Centered {
            EmptyState(
                icon = Icons.Outlined.Search,
                title = "Find someone to message",
                subtitle = "Search the member directory to start a conversation.",
            )
        }
        state.results.isEmpty() && !state.searching -> Centered {
            EmptyState(icon = Icons.Outlined.Search, title = "No matches")
        }
        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.results, key = { it.id }) { member ->
                MemberRow(member = member, baseUrl = baseUrl, onClick = { onPick(member) })
            }
        }
    }
}

@Composable
private fun MemberRow(member: Author, baseUrl: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MemberAvatar(url = mediaUrl(baseUrl, member.avatarPath), initial = member.displayName.firstOrNull())
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName.ifBlank { "@${member.handle}" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (member.handle.isNotBlank()) {
                Text(
                    text = "@${member.handle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun MemberAvatar(url: String?, initial: Char?) {
    Box(
        modifier = Modifier
            .size(40.dp)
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
            Text(text = initial?.uppercase() ?: "?", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
