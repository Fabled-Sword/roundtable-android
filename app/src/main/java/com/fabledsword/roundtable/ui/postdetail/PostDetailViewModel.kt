package com.fabledsword.roundtable.ui.postdetail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.feed.toggleReactionLocally
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.nav.PostDetail
import com.fabledsword.roundtable.posts.PostsRepository
import com.fabledsword.roundtable.promotions.PromotionsRepository
import com.fabledsword.roundtable.reports.ReportTarget
import com.fabledsword.roundtable.reports.ReportsRepository
import com.fabledsword.roundtable.ui.feed.cardReactions
import com.fabledsword.roundtable.ui.feed.reactionTargetId
import com.fabledsword.roundtable.ui.feed.reactionTargetType
import com.fabledsword.roundtable.ui.feed.withCardReactions
import com.fabledsword.roundtable.ui.feed.withReactionUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PostDetailUiState(
    val post: Post? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

/** One promoted post, opened from a permalink: the post itself. React to it,
 *  vote in a poll it carries, rename, delete or report it. Its replies belong
 *  to [PostRepliesViewModel], on the same nav entry.
 */
@HiltViewModel
class PostDetailViewModel @Inject constructor(
    private val posts: PostsRepository,
    private val reactions: ReactionsRepository,
    private val reports: ReportsRepository,
    private val promotions: PromotionsRepository,
    private val realtime: RealtimeClient,
    auth: AuthController,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value
    val currentUserId: String? = auth.currentUser()?.id
    val canModerate: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_CONTENT) == true
    private val postId: String = savedStateHandle.toRoute<PostDetail>().postId

    var state by mutableStateOf(PostDetailUiState())
        private set

    init {
        load()
        observeReactions()
    }

    /** The card here is the same one the stream shows, so it keeps up with
     *  reactions the same way, reusing LiveCards' merge rule rather than
     *  restating it. Not that class itself only because this screen holds one
     *  post in Compose state instead of a list in a flow. */
    private fun observeReactions() {
        viewModelScope.launch {
            realtime.reactions.collect { update ->
                state = state.copy(post = state.post?.withReactionUpdate(update, currentUserId))
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { posts.get(postId) }
                .onSuccess { post -> state = state.copy(post = post, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** The same target the stream's cards use — the anchor, when this promotion
     *  has one (ui.feed.CardReactions explains why). */
    fun togglePostReaction(emoji: String) {
        val post = state.post ?: return
        val previous = post.cardReactions
        state = state.copy(post = post.withCardReactions(toggleReactionLocally(previous, emoji)))
        viewModelScope.launch {
            runCatching { reactions.toggle(post.reactionTargetType, post.reactionTargetId, emoji) }
                .onSuccess { result -> state = state.copy(post = state.post?.withCardReactions(result.reactions)) }
                .onFailure { state = state.copy(post = state.post?.withCardReactions(previous)) }
        }
    }

    /** Take it down. [onDone] navigates away — a permalink to something you just
     *  removed has nothing left to show, unlike the feed where the card stays
     *  visible to its author. */
    fun delete(onDone: () -> Unit) {
        val post = state.post ?: return
        viewModelScope.launch {
            runCatching { posts.delete(post.id) }
                .onSuccess { onDone() }
                .onFailure { state = state.copy(error = DELETE_ERROR) }
        }
    }

    /** Put it back, then re-read the post so the screen shows the server's
     *  version rather than an assumption about what restoring did. */
    fun restore() {
        val post = state.post ?: return
        viewModelScope.launch {
            runCatching { posts.restore(post.id) }
                .onSuccess { load() }
                .onFailure { state = state.copy(error = RESTORE_ERROR) }
        }
    }

    /** Server-authoritative, like the feed's: swap in the post it returns rather
     *  than the string we sent, so a normalized title can't linger looking
     *  accepted. */
    fun retitle(title: String) {
        val post = state.post ?: return
        viewModelScope.launch {
            runCatching { promotions.retitle(post.id, title) }
                .onSuccess { updated -> state = state.copy(post = updated) }
        }
    }

    fun report(category: String, note: String) {
        val post = state.post ?: return
        viewModelScope.launch {
            runCatching { reports.report(ReportTarget.POST, post.id, category, note) }
        }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load this post. Try again."
        const val DELETE_ERROR = "Couldn't delete that. Try again."
        const val RESTORE_ERROR = "Couldn't restore that. Try again."
    }
}
