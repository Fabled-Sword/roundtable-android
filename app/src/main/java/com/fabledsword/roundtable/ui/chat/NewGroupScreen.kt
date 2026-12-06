package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.SearchField
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.mediaUrl

/** Create a standing room: name it, then pick members from the directory. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(
    onBack: () -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    viewModel: NewGroupViewModel = hiltViewModel(),
) {
    val state = viewModel.state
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
                title = { Text("New group") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TextButton(onClick = viewModel::create, enabled = state.canCreate) { Text("Create") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Room name") },
                singleLine = true,
            )
            SearchField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = "Add people",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                text = "${state.selected.size} selected",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            state.error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            GroupResults(state = state, baseUrl = viewModel.baseUrl, onToggle = viewModel::toggleMember)
        }
    }
}

@Composable
private fun GroupResults(state: NewGroupUiState, baseUrl: String?, onToggle: (Author) -> Unit) {
    when {
        state.searching && state.results.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
        state.query.isBlank() -> Centered {
            EmptyState(
                icon = Icons.Outlined.Search,
                title = "Add members",
                subtitle = "Search the directory to add people (optional).",
            )
        }
        state.results.isEmpty() && !state.searching -> Centered {
            EmptyState(icon = Icons.Outlined.Search, title = "No matches")
        }
        else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(state.results, key = { it.id }) { member ->
                GroupMemberRow(
                    member = member,
                    selected = state.selected.any { it.id == member.id },
                    baseUrl = baseUrl,
                    onToggle = { onToggle(member) },
                )
            }
        }
    }
}

@Composable
private fun GroupMemberRow(member: Author, selected: Boolean, baseUrl: String?, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MemberAvatar(url = mediaUrl(baseUrl, member.avatarPath), initial = member.displayName.firstOrNull())
        Text(
            text = member.displayName.ifBlank { "@${member.handle}" },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = selected, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
