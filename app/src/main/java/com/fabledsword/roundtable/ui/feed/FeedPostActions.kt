package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.posts.PostsRepository
import com.fabledsword.roundtable.promotions.PromotionsRepository
import com.fabledsword.roundtable.reports.ReportTarget
import com.fabledsword.roundtable.reports.ReportsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What a viewer can do TO a post in the feed, split out of [FeedViewModel].
 *
 * Not an aesthetic split. detekt caps a class at 11 functions and the view
 * model had reached exactly that — a comment inside `load()` says as much,
 * explaining an inlining done to stay under it. Restoring a removed post was
 * the twelfth, so the cap stopped being a nuisance and became a design note:
 * loading the feed and mutating a post in it are two jobs, and only one of them
 * is about paging.
 *
 * Holds the view model's own state flow rather than a copy, so the two cannot
 * disagree about what the list contains.
 */
class FeedPostActions(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<FeedUiState>,
    private val posts: PostsRepository,
    private val promotions: PromotionsRepository,
    private val reports: ReportsRepository,
    private val currentUserId: String?,
) {

    /**
     * Take a post down.
     *
     * **Your own post is marked removed, not dropped.** The feed returns your
     * own removed posts (`deleted_at IS NULL OR author_id = you`), so dropping
     * it would disagree with the very next refresh — the post would reappear —
     * and would hide the Restore that goes with it. Someone else's post, taken
     * down as a moderator, genuinely stops coming back, so that one is dropped.
     *
     * `removedBy` is set to the author because that is what just happened, and
     * it is the fact [canRestorePost] reads to decide whether Restore shows.
     */
    fun delete(postId: String) {
        val snapshot = state.value.posts
        val own = state.value.posts.find { it.id == postId }?.author?.id == currentUserId
        if (own) {
            state.updatePost(postId) { it.copy(removed = true, removedBy = it.author) }
        } else {
            state.update { s -> s.copy(posts = s.posts.filterNot { it.id == postId }) }
        }
        scope.launch {
            runCatching { posts.delete(postId) }
                .onFailure { state.update { s -> s.copy(posts = snapshot) } }
        }
    }

    /** Put it back. Optimistic, and reverted whole on failure — the server has
     *  the final say on whether this viewer was allowed. */
    fun restore(postId: String) {
        val snapshot = state.value.posts
        state.updatePost(postId) { it.copy(removed = false, removedAt = null, removedBy = null) }
        scope.launch {
            runCatching { posts.restore(postId) }
                .onFailure { state.update { s -> s.copy(posts = snapshot) } }
        }
    }

    /** Retitle your own promotion. Server-authoritative: swap in the post it
     *  returns rather than the string we sent, so a rejected or normalized
     *  title can't linger on screen looking accepted. */
    fun retitle(postId: String, title: String) {
        scope.launch {
            runCatching { promotions.retitle(postId, title) }
                .onSuccess { updated -> state.updatePost(postId) { updated } }
        }
    }

    fun report(postId: String, category: String, note: String) {
        scope.launch {
            runCatching { reports.report(ReportTarget.POST, postId, category, note) }
        }
    }
}

/** Replace one post in the feed. Top-level so the view model and the actions
 *  share one definition — two copies of "find it and swap it" is how a list
 *  ends up updated by one path and not the other. */
internal fun MutableStateFlow<FeedUiState>.updatePost(postId: String, transform: (Post) -> Post) {
    update { s -> s.copy(posts = s.posts.map { p -> if (p.id == postId) transform(p) else p }) }
}
