package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.PostListPane
import com.fabledsword.roundtable.ui.common.retryAction

/**
 * The body of a screen showing one stream of posts, a group's or a tag's or a
 * channel's: card shapes on the first load, a retryable error if that fails,
 * the empty state when there is nothing, and otherwise the list, paging as it
 * is scrolled. Pairs with [PostPager], which fills [state].
 */
@Composable
fun PostStreamContent(
    state: FeedUiState,
    baseUrl: String?,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptySubtitle: String,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleReaction: (postId: String, emoji: String) -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val error = state.error
        when {
            state.loading && state.posts.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.CARDS)
            error != null && state.posts.isEmpty() -> EmptyState(
                icon = Icons.Outlined.CloudOff,
                title = error,
                action = retryAction(onRetry),
            )
            state.posts.isEmpty() -> EmptyState(icon = emptyIcon, title = emptyTitle, subtitle = emptySubtitle)
            else -> PostListPane(
                posts = state.posts,
                baseUrl = baseUrl,
                loadingMore = state.loadingMore,
                onOpenPost = onOpenPost,
                onToggleReaction = onToggleReaction,
                onOpenTag = onOpenTag,
                onOpenUser = onOpenUser,
                onOpenRoom = onOpenRoom,
                onFilterRoom = onFilterRoom,
                onLoadMore = onLoadMore,
                onOpenEvent = onOpenEvent,
            )
        }
    }
}
