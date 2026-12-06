package com.fabledsword.roundtable.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.Capabilities
import com.fabledsword.roundtable.auth.can
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.feed.FeedEvent
import com.fabledsword.roundtable.feed.FeedEventBus
import com.fabledsword.roundtable.feed.FeedRepository
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.models.wire.Burst
import com.fabledsword.roundtable.models.wire.Highlight
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.review.ReviewRepository
import com.fabledsword.roundtable.posts.PostsRepository
import com.fabledsword.roundtable.promotions.PromotionsRepository
import com.fabledsword.roundtable.reports.ReportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FeedUiState(
    val posts: List<Post> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val endReached: Boolean = false,
    // The catch-up surface above the stream. Both halves fail soft: an empty
    // list and a failed fetch look the same, because a block whose whole job
    // is to be skimmable shouldn't report its own errors.
    val highlights: List<Highlight> = emptyList(),
    val bursts: List<Burst> = emptyList(),
)

@HiltViewModel
class FeedViewModel @Inject constructor(
    private val repository: FeedRepository,
    private val auth: AuthController,
    private val feedEvents: FeedEventBus,
    private val reactions: ReactionsRepository,
    private val postsRepo: PostsRepository,
    private val promotions: PromotionsRepository,
    private val reports: ReportsRepository,
    private val review: ReviewRepository,
    realtime: RealtimeClient,
    authStore: AuthStore,
) : ViewModel() {

    // Captured once: the signed-in server, used to build absolute media URLs.
    val baseUrl: String? = authStore.baseUrl.value
    val currentUserId: String? = auth.currentUser()?.id
    // Drives the Restore affordance on a removed post, and nothing else here.
    val canModerate: Boolean = auth.currentUser()?.can(Capabilities.MODERATE_CONTENT) == true

    private val stateFlow = MutableStateFlow(FeedUiState(loading = true))
    val state: StateFlow<FeedUiState> = stateFlow.asStateFlow()

    /** Mutations on a post in this feed. Split out because loading the stream
     *  and changing something in it are different jobs — see FeedPostActions. */
    val postActions = FeedPostActions(
        scope = viewModelScope,
        state = stateFlow,
        posts = postsRepo,
        promotions = promotions,
        reports = reports,
        currentUserId = currentUserId,
    )

    /** Keeps every live promoted card on this screen moving with its room. */
    private val liveCards = LiveCards(viewModelScope, stateFlow, realtime, currentUserId)

    /** `paged` guards the automatic refetch below — see there for why. */
    private val pager = PostPager(viewModelScope, stateFlow, FEED_ERROR) { cursor -> repository.page(cursor) }

    init {
        load()
        observeFeedEvents()
        liveCards.start()
        // Nothing is cached on this device: the stream on screen is in-memory
        // state from one REST call, so a socket drop leaves it frozen at the
        // moment the connection died. With backoff a drop can mean minutes, so
        // coming back up is the signal to refetch.
        //
        // `drop(1)` skips the value that is already there when this starts —
        // init's own load() has covered that one. And `!pager.paged` matters more than
        // it looks: load() resets the cursor, so refreshing under somebody who
        // has scrolled three pages deep would throw them back to the top, which
        // is a worse thing to do to them than the staleness this fixes. That
        // reader still has pull-to-refresh.
        //
        // `liveCards` is what holds the socket open for this screen (it
        // collects reactions); `connected` is a StateFlow and is NOT
        // ref-counted, so a collector on it alone would never see a transition.
        viewModelScope.launch {
            realtime.connected.drop(1).distinctUntilChanged().collect { up ->
                if (up && !pager.paged) load()
            }
        }
    }

    // A promotion made elsewhere arrives on the bus and is prepended (dedup by
    // id), with no full refresh.
    private fun observeFeedEvents() {
        viewModelScope.launch {
            feedEvents.events.collect { event ->
                when (event) {
                    is FeedEvent.Created -> prependPost(event.post)
                }
            }
        }
    }

    private fun prependPost(post: Post) {
        stateFlow.update { state ->
            if (state.posts.any { it.id == post.id }) state else state.copy(posts = listOf(post) + state.posts)
        }
    }

    fun load() {
        // The catch-up block is fetched alongside the feed but independently of
        // it and of itself: three separate coroutines, so one failing can't
        // blank the others. Inlined rather than extracted because detekt caps
        // this class at 11 functions and "load what this screen shows" is one
        // job, not two.
        viewModelScope.launch {
            runCatching { review.highlights() }
                .onSuccess { items -> stateFlow.update { it.copy(highlights = items) } }
        }
        viewModelScope.launch {
            runCatching { review.missedBursts() }
                .onSuccess { items -> stateFlow.update { it.copy(bursts = items) } }
        }
        pager.load()
    }

    fun refresh() {
        stateFlow.update { it.copy(refreshing = true) }
        load()
    }

    fun loadMore() = pager.loadMore()

    fun toggleReaction(postId: String, emoji: String) {
        stateFlow.toggleCardReaction(viewModelScope, reactions, postId, emoji)
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.signOut()
            onDone()
        }
    }

    private companion object {
        const val FEED_ERROR = "Couldn't load the feed. Pull down to try again."
    }
}
