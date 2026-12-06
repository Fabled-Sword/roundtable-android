package com.fabledsword.roundtable.ui.tag

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Tag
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
fun StreamFilterScreen(
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    viewModel: StreamFilterViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text(viewModel.label) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        PostStreamContent(
            state = state,
            baseUrl = viewModel.baseUrl,
            emptyIcon = if (viewModel.isTag) Icons.Outlined.Tag else Icons.Outlined.Forum,
            emptyTitle = "Nothing here yet",
            emptySubtitle = if (viewModel.isTag) {
                "Nothing labelled ${viewModel.label} so far."
            } else {
                "Nothing has been promoted out of ${viewModel.label} yet."
            },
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
