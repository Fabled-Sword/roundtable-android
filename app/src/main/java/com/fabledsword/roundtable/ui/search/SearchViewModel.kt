package com.fabledsword.roundtable.ui.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.SearchResults
import com.fabledsword.roundtable.search.SearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val results: SearchResults = SearchResults(),
    val loading: Boolean = false,
    val searched: Boolean = false,
    val error: String? = null,
)

/** Live, grouped multi-type search: as you type (debounced) it fetches a capped
 *  bucket per kind (posts/people/groups/events/chat) in one round trip. Tapping a
 *  result opens its full surface — the search screen itself stays a light jumper. */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: SearchRepository,
    authStore: AuthStore,
) : ViewModel() {

    val baseUrl: String? = authStore.baseUrl.value

    var query by mutableStateOf("")
        private set

    private val stateFlow = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = stateFlow.asStateFlow()
    private var searchJob: Job? = null

    fun onQueryChange(value: String) {
        query = value
        searchJob?.cancel()
        val q = value.trim()
        if (q.isEmpty()) {
            stateFlow.update { SearchUiState() }
            return
        }
        searchJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            runSearch(q)
        }
    }

    // IME "search" action: run immediately without waiting out the debounce.
    fun search() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch { runSearch(q) }
    }

    private suspend fun runSearch(q: String) {
        stateFlow.update { it.copy(loading = true, error = null, searched = true) }
        runCatching { repository.searchAll(q, RESULT_LIMIT) }
            .onSuccess { res -> stateFlow.update { it.copy(results = res, loading = false) } }
            .onFailure { stateFlow.update { it.copy(loading = false, error = SEARCH_ERROR) } }
    }

    private companion object {
        const val DEBOUNCE_MS = 250L
        const val RESULT_LIMIT = 10
        const val SEARCH_ERROR = "Search failed. Try again."
    }
}
