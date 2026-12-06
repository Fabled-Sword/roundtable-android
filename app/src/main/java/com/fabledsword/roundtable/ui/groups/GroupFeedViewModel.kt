package com.fabledsword.roundtable.ui.groups

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.feed.FeedEvent
import com.fabledsword.roundtable.feed.FeedEventBus
import com.fabledsword.roundtable.feed.FeedRepository
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.nav.GroupFeed
import com.fabledsword.roundtable.ui.feed.FeedUiState
import com.fabledsword.roundtable.ui.feed.LiveCards
import com.fabledsword.roundtable.ui.feed.PostPager
import com.fabledsword.roundtable.ui.feed.toggleCardReaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** A single group's stream (GET /api/posts?group=). Reuses the feed's list state
 *  + optimistic reaction pattern, exactly like the tag feed. */
@HiltViewModel
class GroupFeedViewModel @Inject constructor(
    private val repository: FeedRepository,
    private val reactions: ReactionsRepository,
    private val feedEvents: FeedEventBus,
    realtime: RealtimeClient,
    auth: AuthController,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    // Whose `you` a live reaction frame is about — see applyReactionFrame.
    private val currentUserId: String? = auth.currentUser()?.id
    private val route: GroupFeed = savedStateHandle.toRoute<GroupFeed>()
    val groupId: String = route.groupId
    val groupName: String = route.groupName

    private val stateFlow = MutableStateFlow(FeedUiState(loading = true))
    val state: StateFlow<FeedUiState> = stateFlow.asStateFlow()
    private val pager = PostPager(viewModelScope, stateFlow, FEED_ERROR) { cursor ->
        repository.page(cursor, group = groupId)
    }

    /** Same live transcripts as the main stream — a group's channels are where
     *  most of its promotions come from, so this is the surface that shows it. */
    private val liveCards = LiveCards(viewModelScope, stateFlow, realtime, currentUserId)

    init {
        load()
        observeNewPosts()
        liveCards.start()
    }

    // A promotion out of one of this group's channels arrives on the bus;
    // prepend it so it shows on return without a manual refresh.
    private fun observeNewPosts() {
        viewModelScope.launch {
            feedEvents.events.collect { event ->
                if (event is FeedEvent.Created && event.post.group?.id == groupId) prepend(event.post)
            }
        }
    }

    private fun prepend(post: Post) {
        stateFlow.update { s ->
            if (s.posts.any { it.id == post.id }) s else s.copy(posts = listOf(post) + s.posts)
        }
    }

    fun load() = pager.load()

    fun loadMore() = pager.loadMore()

    fun toggleReaction(postId: String, emoji: String) {
        stateFlow.toggleCardReaction(viewModelScope, reactions, postId, emoji)
    }

    private companion object {
        const val FEED_ERROR = "Couldn't load this group's posts. Try again."
    }
}
