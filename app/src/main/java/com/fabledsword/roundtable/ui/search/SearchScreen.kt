package com.fabledsword.roundtable.ui.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.models.wire.SearchResults
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.SearchField
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onSeeAll: (String, String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                navigationIcon = { BackButton(onBack) },
                title = {
                    SearchField(
                        value = viewModel.query,
                        onValueChange = viewModel::onQueryChange,
                        placeholder = "Search Roundtable",
                        onSearch = viewModel::search,
                        autoFocus = true,
                    )
                },
            )
        },
    ) { padding ->
        SearchBody(
            state = state,
            baseUrl = viewModel.baseUrl,
            onOpenPost = onOpenPost,
            onOpenUser = onOpenUser,
            onOpenGroup = onOpenGroup,
            onOpenEvent = onOpenEvent,
            onOpenRoom = onOpenRoom,
            onSeeAll = { type -> onSeeAll(viewModel.query, type) },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

@Composable
private fun SearchBody(
    state: SearchUiState,
    baseUrl: String?,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onSeeAll: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = state.error
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        when {
            state.loading && state.results.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
            error != null && state.results.isEmpty() ->
                EmptyState(icon = Icons.Outlined.CloudOff, title = "Search failed", subtitle = error)
            !state.searched -> EmptyState(
                icon = Icons.Outlined.Search,
                title = "Search Roundtable",
                subtitle = "Find posts, people, groups, events, and chat.",
            )
            state.results.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Search,
                title = "No results",
                subtitle = "Nothing matched your search.",
            )
            else -> SearchResultsList(
                results = state.results,
                baseUrl = baseUrl,
                onOpenPost = onOpenPost,
                onOpenUser = onOpenUser,
                onOpenGroup = onOpenGroup,
                onOpenEvent = onOpenEvent,
                onOpenRoom = onOpenRoom,
                onSeeAll = onSeeAll,
            )
        }
    }
}

@Composable
private fun SearchResultsList(
    results: SearchResults,
    baseUrl: String?,
    onOpenPost: (postId: String, replyId: String?) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenEvent: (String) -> Unit,
    onOpenRoom: (String, String) -> Unit,
    onSeeAll: (String) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (results.posts.isNotEmpty()) {
            item(key = "h-posts") { SearchSectionHeader("Posts") }
            items(results.posts, key = { "post-${it.id}" }) { post ->
                PostResultRow(post = post, onOpen = { onOpenPost(post.id, null) })
            }
            if (results.hasMore["posts"] == true) item(key = "more-posts") { SeeAllRow { onSeeAll("posts") } }
        }
        if (results.people.isNotEmpty()) {
            item(key = "h-people") { SearchSectionHeader("People") }
            items(results.people, key = { "person-${it.id}" }) { person ->
                PersonResultRow(person = person, baseUrl = baseUrl, onOpen = { onOpenUser(person.handle) })
            }
            if (results.hasMore["people"] == true) item(key = "more-people") { SeeAllRow { onSeeAll("people") } }
        }
        if (results.groups.isNotEmpty()) {
            item(key = "h-groups") { SearchSectionHeader("Groups") }
            items(results.groups, key = { "group-${it.id}" }) { group ->
                GroupResultRow(group = group, onOpen = { onOpenGroup(group.id) })
            }
            if (results.hasMore["groups"] == true) item(key = "more-groups") { SeeAllRow { onSeeAll("groups") } }
        }
        if (results.events.isNotEmpty()) {
            item(key = "h-events") { SearchSectionHeader("Events") }
            items(results.events, key = { "event-${it.id}" }) { event ->
                EventResultRow(event = event, onOpen = { onOpenEvent(event.id) })
            }
            if (results.hasMore["events"] == true) item(key = "more-events") { SeeAllRow { onSeeAll("events") } }
        }
        if (results.messages.isNotEmpty()) {
            item(key = "h-messages") { SearchSectionHeader("Chat") }
            items(results.messages, key = { "msg-${it.id}" }) { message ->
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
            if (results.hasMore["messages"] == true) item(key = "more-messages") { SeeAllRow { onSeeAll("messages") } }
        }
    }
}

private fun SearchResults.isEmpty(): Boolean =
    posts.isEmpty() && people.isEmpty() && groups.isEmpty() && events.isEmpty() && messages.isEmpty()
