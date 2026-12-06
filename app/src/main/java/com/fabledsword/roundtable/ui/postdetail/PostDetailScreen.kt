package com.fabledsword.roundtable.ui.postdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.chat.MessageActions
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.ConfirmDialog
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.ReportDialog
import com.fabledsword.roundtable.ui.feed.PostCard
import com.fabledsword.roundtable.ui.feed.PostCardActions
import com.fabledsword.roundtable.ui.feed.RenameDialog
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

/** One promoted post, opened from the stream, a notification or a channel's
 *  "Promoted" chip: the messages it holds, then its replies, then the box to
 *  write one. Replies live here, never in the channel the post came from.
 */
@Composable
fun PostDetailScreen(
    onBack: () -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel(),
) {
    var confirmingDelete by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    PostDetailScaffold(
        viewModel = viewModel,
        onBack = onBack,
        onOpenTag = onOpenTag,
        onOpenUser = onOpenUser,
        onOpenRoom = onOpenRoom,
        onFilterRoom = onFilterRoom,
        onOpenEvent = onOpenEvent,
        onDelete = { confirmingDelete = true },
        onReport = { reporting = true },
        onRename = { renaming = true },
    )
    // Every entry the overflow menu can show is wired. A menu item that opens
    // nothing is worse than one that isn't there.
    RenameDialog(
        post = viewModel.state.post?.takeIf { renaming },
        onConfirm = { _, title -> viewModel.retitle(title) },
        onDismiss = { renaming = false },
    )
    if (confirmingDelete) {
        ConfirmDialog(
            title = "Delete post?",
            // Truthful now that Restore exists: your own takedown is reversible,
            // and saying "can't be undone" would be a scarier lie than the
            // thing it is warning about.
            body = "It stops showing in the stream. You can put it back afterwards.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmingDelete = false
                viewModel.delete(onBack)
            },
            onDismiss = { confirmingDelete = false },
        )
    }
    if (reporting) {
        ReportDialog(
            onSubmit = { category, note ->
                viewModel.report(category, note)
                reporting = false
            },
            onDismiss = { reporting = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PostDetailScaffold(
    viewModel: PostDetailViewModel,
    onBack: () -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onRename: () -> Unit,
) {
    val state = viewModel.state
    // The same entry's second view model: the post's replies and reply box.
    val replies: PostRepliesViewModel = hiltViewModel()
    val replyActions = rememberReplyActions(replies, onOpenUser)
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Promoted") },
                navigationIcon = { BackButton(onBack) },
            )
        },
        bottomBar = { state.post?.promotion?.let { PostReplyBar(it, replies) } },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.loading && state.post == null -> LoadingPlaceholder(PlaceholderLayout.DETAIL)
                state.post == null -> DetailError(message = state.error, onRetry = viewModel::load)
                else -> DetailContent(
                    state = state,
                    viewModel = viewModel,
                    replies = PostRepliesSlot(replies, replyActions),
                    actions = PostCardActions(
                        onToggleReaction = viewModel::togglePostReaction,
                        onReport = onReport,
                        onRename = onRename,
                        onDelete = onDelete,
                        onRestore = viewModel::restore,
                        onOpenTag = onOpenTag,
                        onOpenUser = onOpenUser,
                        onOpenRoom = onOpenRoom,
                        onFilterRoom = onFilterRoom,
                        onOpenEvent = onOpenEvent,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DetailContent(
    state: PostDetailUiState,
    viewModel: PostDetailViewModel,
    replies: PostRepliesSlot,
    actions: PostCardActions,
) {
    val post = state.post ?: return
    val listState = rememberLazyListState()
    JumpToReply(listState, replies.viewModel)
    // The card, then each reply as its own row, so a long conversation scrolls
    // as one list.
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PostCard(
                post = post,
                baseUrl = viewModel.baseUrl,
                currentUserId = viewModel.currentUserId,
                actions = actions,
                // A permalink is where you land from a notification or a share,
                // so it needs the same reach as the card in the stream —
                // reporting someone else's post, or taking down your own.
                showOverflow = true,
                canModerate = viewModel.canModerate,
            )
        }
        post.promotion?.let { promotion ->
            postReplies(promotion, replies.viewModel, viewModel.baseUrl, replies.actions)
        }
    }
}

/** Opened at a reply: page the replies until it has loaded, then scroll to it,
 *  once. A reply that is gone by now leaves the screen at the top. */
@Composable
private fun JumpToReply(listState: LazyListState, replies: PostRepliesViewModel) {
    val target = replies.jumpTo ?: return
    var done by rememberSaveable(target) { mutableStateOf(false) }
    val state = replies.state
    LaunchedEffect(target, state.replies, state.cursor, state.loading) {
        if (done || state.loading) return@LaunchedEffect
        val index = state.replies.indexOfFirst { it.id == target }
        when {
            index >= 0 -> {
                listState.animateScrollToItem(FIRST_REPLY_ROW + index)
                done = true
            }
            state.cursor != null -> replies.loadMore()
            else -> done = true
        }
    }
}

// The list's first reply row: after the post's card and the replies heading.
private const val FIRST_REPLY_ROW = 2

/** The replies' view model and the long-press actions for their rows,
 *  handed down together. */
internal class PostRepliesSlot(val viewModel: PostRepliesViewModel, val actions: MessageActions)

@Composable
private fun DetailError(message: String?, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(text = message ?: "Something went wrong.", style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}
