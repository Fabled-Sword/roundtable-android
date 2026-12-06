package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Feed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.ui.common.ConfirmDialog
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.ReportDialog
import com.fabledsword.roundtable.ui.rules.RulesBanner
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import com.fabledsword.roundtable.ui.theme.ButtonShape

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    header: HeaderActions,
    // The rules banner's own way out. Not a header action: it belongs to this
    // screen's banner, and the header stopped carrying destinations when they
    // moved into the drawer.
    onOpenRules: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    viewModel: FeedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<Post?>(null) }
    var pendingReport by remember { mutableStateOf<String?>(null) }
    var pendingRename by remember { mutableStateOf<Post?>(null) }
    val actionsFor: (Post) -> PostCardActions = { post ->
        PostCardActions(
            onToggleReaction = { emoji -> viewModel.toggleReaction(post.id, emoji) },
            onReport = { pendingReport = post.id },
            onRename = { pendingRename = post },
            onDelete = { pendingDelete = post },
            // No confirmation: putting something back is not the destructive
            // half, and the server refuses it anyway where it isn't allowed.
            onRestore = { viewModel.postActions.restore(post.id) },
            onOpenTag = onOpenTag,
            onOpenUser = onOpenUser,
            onOpenRoom = onOpenRoom,
            onFilterRoom = onFilterRoom,
            onOpenEvent = onOpenEvent,
        )
    }
    FeedScaffold(
        viewModel = viewModel,
        state = state,
        header = header,
        onOpenRules = onOpenRules,
        onOpenPost = onOpenPost,
        onOpenRoom = onOpenRoom,
        actionsFor = actionsFor,
    )
    FeedActionDialogs(
        pendingDelete = pendingDelete,
        currentUserId = viewModel.currentUserId,
        pendingReport = pendingReport,
        onDeletePost = viewModel.postActions::delete,
        onReportPost = viewModel.postActions::report,
        onDismissDelete = { pendingDelete = null },
        onDismissReport = { pendingReport = null },
    )
    RenameDialog(
        post = pendingRename,
        onConfirm = { post, title -> viewModel.postActions.retitle(post.id, title) },
        onDismiss = { pendingRename = null },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedScaffold(
    viewModel: FeedViewModel,
    state: FeedUiState,
    header: HeaderActions,
    onOpenRules: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    actionsFor: (Post) -> PostCardActions,
) {
    // No compose FAB: nothing is authored into the stream. A post gets here by
    // being promoted out of a channel, so the only way in is from a conversation.
    Scaffold(
        topBar = { RoundtableTopBar(title = "Promoted", actions = header) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // "Rules updated" banner (renders nothing unless an ack is pending).
            RulesBanner(onReview = onOpenRules)
            // The catch-up surface. Renders nothing when there's nothing to
            // catch up on, so it costs the stream no space on a quiet day.
            ReviewSection(
                highlights = state.highlights,
                bursts = state.bursts,
                onOpenPost = onOpenPost,
                onOpenRoom = onOpenRoom,
            )
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                FeedContent(
                    state = state,
                    baseUrl = viewModel.baseUrl,
                    currentUserId = viewModel.currentUserId,
                    canModerate = viewModel.canModerate,
                    onRetry = viewModel::load,
                    onLoadMore = viewModel::loadMore,
                    onOpenPost = onOpenPost,
                    actionsFor = actionsFor,
                )
            }
        }
        // Post-login update check + prompt (renders nothing when there's no update).
    }
}

@Composable
private fun FeedActionDialogs(
    pendingDelete: Post?,
    currentUserId: String?,
    pendingReport: String?,
    onDeletePost: (String) -> Unit,
    onReportPost: (String, String, String) -> Unit,
    onDismissDelete: () -> Unit,
    onDismissReport: () -> Unit,
) {
    pendingDelete?.let { post ->
        ConfirmDialog(
            title = "Delete post?",
            // "This can't be undone" stopped being true when Restore landed:
            // an author may put back what they removed themselves. Saying
            // otherwise is a scarier lie than the thing it warns about — and
            // for someone else's post, taken down as a moderator, the honest
            // line is that it leaves your stream rather than that it's final.
            body = if (post.author?.id == currentUserId) {
                "It stops showing in the stream. You can put it back afterwards."
            } else {
                "It stops showing in the stream for everyone."
            },
            confirmLabel = "Delete",
            onConfirm = {
                onDeletePost(post.id)
                onDismissDelete()
            },
            onDismiss = onDismissDelete,
        )
    }
    pendingReport?.let { id ->
        ReportDialog(
            onSubmit = { category, note ->
                onReportPost(id, category, note)
                onDismissReport()
            },
            onDismiss = onDismissReport,
        )
    }
}

@Composable
private fun FeedContent(
    state: FeedUiState,
    baseUrl: String?,
    currentUserId: String?,
    canModerate: Boolean,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenPost: (String) -> Unit,
    actionsFor: (Post) -> PostCardActions,
) {
    val listState = rememberLazyListState()
    val postCount = state.posts.size
    // Re-key on postCount so the derived trigger sees each grown page, while the
    // scroll read stays inside derivedStateOf (no recompose per scroll frame).
    val shouldLoadMore by remember(postCount) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            postCount > 0 && last >= postCount - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMore()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val error = state.error
        when {
            state.loading && state.posts.isEmpty() ->
                item { LoadingPlaceholder(PlaceholderLayout.CARDS, contentPadding = 0.dp) }

            error != null && state.posts.isEmpty() ->
                item { FeedError(message = error, onRetry = onRetry) }

            state.posts.isEmpty() ->
                item { EmptyFeed() }

            else -> postRows(state, baseUrl, currentUserId, canModerate, onOpenPost, actionsFor)
        }
    }
}

/** The stream itself, plus the spinner that trails it while the next page
 *  loads. Split out of [FeedContent], which is at detekt's body-length ceiling
 *  — the paging bookkeeping above is already the whole budget. */
private fun LazyListScope.postRows(
    state: FeedUiState,
    baseUrl: String?,
    currentUserId: String?,
    canModerate: Boolean,
    onOpenPost: (String) -> Unit,
    actionsFor: (Post) -> PostCardActions,
) {
    items(items = state.posts, key = { it.id }) { post ->
        PostCard(
            post = post,
            baseUrl = baseUrl,
            currentUserId = currentUserId,
            actions = actionsFor(post),
            onOpen = { onOpenPost(post.id) },
            canModerate = canModerate,
        )
    }
    if (state.loadingMore) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun LazyItemScope.FeedError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillParentMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}

@Composable
private fun LazyItemScope.EmptyFeed() {
    Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
        // Points at the channels, not at a composer: this surface can't be
        // written to, only promoted into.
        EmptyState(
            icon = Icons.Outlined.Feed,
            title = "Nothing promoted yet",
            subtitle = "When someone finds a conversation worth keeping, they promote it " +
                "here. Head into a channel to start one.",
        )
    }
}

private const val PREFETCH_DISTANCE = 3
