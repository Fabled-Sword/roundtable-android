package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.ui.feed.PostCard
import com.fabledsword.roundtable.ui.feed.PostCardActions

/**
 * A keyset-paginated list of posts (search results, a tag feed) rendered with the
 * shared [PostCard]. Overflow menu hidden (no own-post actions here); reactions,
 * tag-taps, and open-detail are wired through. Prefetches near the end via
 * [onLoadMore].
 */
@Composable
fun PostListPane(
    posts: List<Post>,
    baseUrl: String?,
    loadingMore: Boolean,
    onOpenPost: (String) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onOpenTag: (String) -> Unit,
    onOpenUser: (String) -> Unit,
    // Open the room behind a promotion. Defaulted so callers that can't navigate
    // to chat simply don't offer the link, rather than offering a dead one.
    onOpenRoom: (roomId: String, title: String) -> Unit = { _, _ -> },
    onFilterRoom: (roomId: String, label: String) -> Unit = { _, _ -> },
    onLoadMore: () -> Unit,
    // Open the event a promoted poll became; null hides that link.
    onOpenEvent: ((eventId: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val count = posts.size
    val shouldLoadMore by remember(count) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            count > 0 && last >= count - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) onLoadMore() }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(posts, key = { it.id }) { post ->
            PostCard(
                post = post,
                baseUrl = baseUrl,
                currentUserId = null,
                actions = PostCardActions(
                    onToggleReaction = { emoji -> onToggleReaction(post.id, emoji) },
                    onOpenTag = onOpenTag,
                    onOpenUser = onOpenUser,
                    onOpenRoom = onOpenRoom,
                    onFilterRoom = onFilterRoom,
                    onOpenEvent = onOpenEvent,
                ),
                onOpen = { onOpenPost(post.id) },
                showOverflow = false,
            )
        }
        if (loadingMore) {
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

private const val PREFETCH_DISTANCE = 3
