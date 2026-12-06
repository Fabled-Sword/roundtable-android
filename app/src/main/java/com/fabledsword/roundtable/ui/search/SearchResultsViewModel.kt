package com.fabledsword.roundtable.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.SearchMessage
import com.fabledsword.roundtable.nav.SearchResultsView
import com.fabledsword.roundtable.search.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchResultsUiState(
    val posts: List<Post> = emptyList(),
    val people: List<Author> = emptyList(),
    val groups: List<Group> = emptyList(),
    val events: List<EventSummary> = emptyList(),
    val messages: List<SearchMessage> = emptyList(),
    val total: Int = 0,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
)

/** Backs the "See all" focused view: a full, offset-paginated list of one search
 *  [type] for [query]. Prefetches the next page as the list nears its end. */
@HiltViewModel
class SearchResultsViewModel @Inject constructor(
    private val repository: SearchRepository,
    authStore: AuthStore,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<SearchResultsView>()
    val query: String = route.query
    val type: String = route.type
    val baseUrl: String? = authStore.baseUrl.value

    private val stateFlow = MutableStateFlow(SearchResultsUiState())
    val state: StateFlow<SearchResultsUiState> = stateFlow.asStateFlow()
    private var nextOffset: Int? = 0

    init {
        loadMore()
    }

    fun loadMore() {
        val off = nextOffset
        val s = stateFlow.value
        if (off == null || s.loading || s.loadingMore) return
        val initial = off == 0
        stateFlow.update { it.copy(loading = initial, loadingMore = !initial, error = null) }
        viewModelScope.launch {
            runCatching { loadPage(off) }
                .onFailure {
                    stateFlow.update { it.copy(loading = false, loadingMore = false, error = LOAD_ERROR) }
                }
        }
    }

    private suspend fun loadPage(offset: Int) {
        nextOffset = when (type) {
            "posts" -> repository.searchPostsPage(query, offset).also { p ->
                stateFlow.update { it.copy(posts = it.posts + p.items, total = p.total) }
            }.nextOffset
            "people" -> repository.searchPeoplePage(query, offset).also { p ->
                stateFlow.update { it.copy(people = it.people + p.items, total = p.total) }
            }.nextOffset
            "groups" -> repository.searchGroupsPage(query, offset).also { p ->
                stateFlow.update { it.copy(groups = it.groups + p.items, total = p.total) }
            }.nextOffset
            "events" -> repository.searchEventsPage(query, offset).also { p ->
                stateFlow.update { it.copy(events = it.events + p.items, total = p.total) }
            }.nextOffset
            "messages" -> repository.searchMessagesPage(query, offset).also { p ->
                stateFlow.update { it.copy(messages = it.messages + p.items, total = p.total) }
            }.nextOffset
            else -> null
        }
        stateFlow.update { it.copy(loading = false, loadingMore = false, endReached = nextOffset == null) }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load results. Try again."
    }
}
