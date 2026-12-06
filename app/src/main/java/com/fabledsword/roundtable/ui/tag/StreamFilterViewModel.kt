package com.fabledsword.roundtable.ui.tag

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.feed.FeedRepository
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.nav.StreamFilter
import com.fabledsword.roundtable.ui.feed.FeedUiState
import com.fabledsword.roundtable.ui.feed.LiveCards
import com.fabledsword.roundtable.ui.feed.PostPager
import com.fabledsword.roundtable.ui.feed.toggleCardReaction
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * The stream filtered to one label — either axis.
 *
 * One view model for both because they differ only in which query param carries
 * the filter: PURPOSE is `?tag=`, ORIGIN is `?room=`, and everything else
 * (paging, optimistic reactions, empty and error states) is identical. A second
 * copy of this would be ninety lines that drift.
 */
@HiltViewModel
class StreamFilterViewModel @Inject constructor(
    private val repository: FeedRepository,
    private val reactions: ReactionsRepository,
    realtime: RealtimeClient,
    auth: AuthController,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    // Whose `you` a live reaction frame is about — see applyReactionFrame.
    private val currentUserId: String? = auth.currentUser()?.id
    private val route: StreamFilter = savedStateHandle.toRoute<StreamFilter>()
    val label: String = route.label

    /** Which axis is filtering — PURPOSE (a tag) or ORIGIN (a channel). Only the
     *  empty state and its icon differ; the loading is identical. */
    val isTag: Boolean = route.tag != null

    private val stateFlow = MutableStateFlow(FeedUiState(loading = true))
    val state: StateFlow<FeedUiState> = stateFlow.asStateFlow()
    private val pager = PostPager(viewModelScope, stateFlow, LOAD_ERROR) { cursor ->
        repository.page(cursor, tag = route.tag, room = route.roomId)
    }

    /** Same live transcripts as the main stream: a filtered view of the feed is
     *  still the feed. */
    private val liveCards = LiveCards(viewModelScope, stateFlow, realtime, currentUserId)

    init {
        load()
        liveCards.start()
    }

    fun load() = pager.load()

    fun loadMore() = pager.loadMore()

    fun toggleReaction(postId: String, emoji: String) {
        stateFlow.toggleCardReaction(viewModelScope, reactions, postId, emoji)
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load that. Try again."
    }
}
