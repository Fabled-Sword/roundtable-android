package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.models.wire.FeedPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Pages a stream of posts into a [FeedUiState]: the first page on [load], and
 * the next on [loadMore] as the reader nears the end. The main stream, a
 * group's stream and a tag's or channel's stream share it; they differ only in
 * what [fetch] asks for.
 */
class PostPager(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<FeedUiState>,
    /** Shown in place of the list when the first page fails. */
    private val loadError: String,
    private val fetch: suspend (cursor: String?) -> FeedPage,
) {
    private var cursor: String? = null

    /** Whether the reader has gone past the first page since the last [load]. */
    var paged = false
        private set

    /** Fetch the first page, replacing the list; ends a pull-to-refresh. */
    fun load() {
        paged = false
        scope.launch {
            state.update { it.copy(loading = it.posts.isEmpty(), error = null) }
            runCatching { fetch(null) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    state.update {
                        it.copy(
                            posts = page.items,
                            loading = false,
                            refreshing = false,
                            endReached = page.nextCursor == null,
                            error = null,
                        )
                    }
                }
                .onFailure { state.update { it.copy(loading = false, refreshing = false, error = loadError) } }
        }
    }

    /** Append the next page, unless one is already loading or there is none.
     *  A failure only stops the spinner; scrolling back to the end asks again. */
    fun loadMore() {
        val next = cursor
        val current = state.value
        if (next == null || current.loadingMore || current.endReached) return
        scope.launch {
            state.update { it.copy(loadingMore = true) }
            runCatching { fetch(next) }
                .onSuccess { page ->
                    cursor = page.nextCursor
                    paged = true
                    state.update {
                        it.copy(
                            posts = it.posts + page.items,
                            loadingMore = false,
                            endReached = page.nextCursor == null,
                        )
                    }
                }
                .onFailure { state.update { it.copy(loadingMore = false) } }
        }
    }
}
