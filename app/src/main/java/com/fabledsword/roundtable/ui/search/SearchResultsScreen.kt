package com.fabledsword.roundtable.ui.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

private const val PREFETCH_DISTANCE = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchResultsScreen(
    onBack: () -> Unit,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    viewModel: SearchResultsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("${searchTypeLabel(viewModel.type)} · ${state.total}") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        SearchResultsBody(
            type = viewModel.type,
            state = state,
            baseUrl = viewModel.baseUrl,
            onOpenPost = onOpenPost,
            onOpenUser = onOpenUser,
            onOpenGroup = onOpenGroup,
            onOpenEvent = onOpenEvent,
            onOpenRoom = onOpenRoom,
            onLoadMore = viewModel::loadMore,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

@Composable
private fun SearchResultsBody(
    type: String,
    state: SearchResultsUiState,
    baseUrl: String?,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = state.error
    val empty = activeCount(type, state) == 0
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            state.loading && empty -> LoadingPlaceholder(PlaceholderLayout.ROWS)
            error != null && empty ->
                EmptyState(icon = Icons.Outlined.CloudOff, title = "Couldn't load results", subtitle = error)
            empty -> EmptyState(
                icon = Icons.Outlined.Search,
                title = "No results",
                subtitle = "Nothing matched your search.",
            )
            else -> SearchResultsList(
                type = type,
                state = state,
                baseUrl = baseUrl,
                onOpenPost = onOpenPost,
                onOpenUser = onOpenUser,
                onOpenGroup = onOpenGroup,
                onOpenEvent = onOpenEvent,
                onOpenRoom = onOpenRoom,
                onLoadMore = onLoadMore,
            )
        }
    }
}

@Composable
private fun SearchResultsList(
    type: String,
    state: SearchResultsUiState,
    baseUrl: String?,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    val count = activeCount(type, state)
    val shouldLoadMore by remember(count) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            count > 0 && last >= count - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) onLoadMore() }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        when (type) {
            "posts" -> items(state.posts, key = { it.id }) { post ->
                PostResultRow(post = post, onOpen = { onOpenPost(post.id, null) })
            }
            "people" -> items(state.people, key = { it.id }) { person ->
                PersonResultRow(person = person, baseUrl = baseUrl, onOpen = { onOpenUser(person.handle) })
            }
            "groups" -> items(state.groups, key = { it.id }) { group ->
                GroupResultRow(group = group, onOpen = { onOpenGroup(group.id) })
            }
            "events" -> items(state.events, key = { it.id }) { event ->
                EventResultRow(event = event, onOpen = { onOpenEvent(event.id) })
            }
            "messages" -> items(state.messages, key = { it.id }) { message ->
                MessageResultRow(
                    message = message,
                    onOpen = {
                        val post = message.threadPostId
                        if (post != null) {
                            onOpenPost(post, message.id)
                        } else {
                            onOpenRoom(message.room.id, message.room.name ?: "Chat")
                        }
                    },
                )
            }
        }
        if (state.loadingMore) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

private fun activeCount(type: String, state: SearchResultsUiState): Int = when (type) {
    "posts" -> state.posts.size
    "people" -> state.people.size
    "groups" -> state.groups.size
    "events" -> state.events.size
    "messages" -> state.messages.size
    else -> 0
}

private fun searchTypeLabel(type: String): String = when (type) {
    "posts" -> "Posts"
    "people" -> "People"
    "groups" -> "Groups"
    "events" -> "Events"
    "messages" -> "Chat"
    else -> "Results"
}
