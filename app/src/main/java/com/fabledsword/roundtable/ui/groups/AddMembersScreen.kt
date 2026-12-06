package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMembersScreen(
    onBack: () -> Unit,
    viewModel: AddMembersViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Invite people") },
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
                placeholder = "Search by name or @handle",
                modifier = Modifier.padding(16.dp),
                autoFocus = true,
            )
            // The member list won't change until people accept, so without
            // this the screen looks like nothing happened.
            if (state.invitedCount > 0) {
                Text(
                    text = if (state.invitedCount == 1) {
                        "1 invitation sent."
                    } else {
                        "${state.invitedCount} invitations sent."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            AddMembersResults(state = state, baseUrl = viewModel.baseUrl, onAdd = viewModel::invite)
        }
    }
}

@Composable
private fun AddMembersResults(state: AddMembersUiState, baseUrl: String?, onAdd: (String) -> Unit) {
    val error = state.error
    when {
        state.searching && state.results.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
        error != null && state.results.isEmpty() -> CenteredNote {
            EmptyState(icon = Icons.Outlined.CloudOff, title = "Search failed", subtitle = error)
        }
        state.query.isNotBlank() && state.results.isEmpty() -> CenteredNote {
            EmptyState(icon = Icons.Outlined.Search, title = "No matches")
        }
        state.query.isBlank() -> CenteredNote {
            EmptyState(
                icon = Icons.Outlined.Search,
                title = "Invite someone",
                subtitle = "They choose whether to accept — nothing reaches " +
                    "them until they do.",
            )
        }
        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.results, key = { it.id }) { user ->
                UserResultRow(user = user, baseUrl = baseUrl, onAdd = { onAdd(user.id) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun CenteredNote(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun UserResultRow(user: Author, baseUrl: String?, onAdd: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResultAvatar(
            url = mediaUrl(baseUrl, user.avatarPath),
            initial = user.displayName.trim().firstOrNull(),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.displayName.takeIf { it.isNotBlank() } ?: "@${user.handle}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "@${user.handle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onAdd) { Text("Invite") }
    }
}

@Composable
private fun ResultAvatar(url: String?, initial: Char?) {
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
