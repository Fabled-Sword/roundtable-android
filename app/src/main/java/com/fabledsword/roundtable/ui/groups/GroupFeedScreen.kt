package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Feed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.feed.PostStreamContent
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupFeedScreen(
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    viewModel: GroupFeedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // No posting FAB. A group's stream fills from its own channels, by someone
    // promoting a conversation out of one.
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text(viewModel.groupName) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        PostStreamContent(
            state = state,
            baseUrl = viewModel.baseUrl,
            emptyIcon = Icons.Outlined.Feed,
            emptyTitle = "Nothing promoted yet",
            emptySubtitle = "Conversations promoted from this group's channels land here.",
            onRetry = viewModel::load,
            onLoadMore = viewModel::loadMore,
            onToggleReaction = viewModel::toggleReaction,
            onOpenPost = onOpenPost,
            onOpenTag = onOpenTag,
            onOpenUser = onOpenUser,
            onOpenRoom = onOpenRoom,
            onFilterRoom = onFilterRoom,
            onOpenEvent = onOpenEvent,
            modifier = Modifier.padding(padding),
        )
    }
}
