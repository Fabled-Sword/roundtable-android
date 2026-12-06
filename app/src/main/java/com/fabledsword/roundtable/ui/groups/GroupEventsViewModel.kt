package com.fabledsword.roundtable.ui.groups

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.events.EventsRepository
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.nav.GroupDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class GroupEventsUiState(
    val events: List<EventSummary> = emptyList(),
    val loading: Boolean = true,
)

/** Backs the inline "Events" block on a group's detail page: this group's upcoming
 *  events (occurrence-expanded server-side). Shares the GroupDetail nav entry, so
 *  the group id comes from that route. */
@HiltViewModel
class GroupEventsViewModel @Inject constructor(
    private val repository: EventsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val groupId: String = savedStateHandle.toRoute<GroupDetail>().groupId

    var state by mutableStateOf(GroupEventsUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            runCatching { repository.list(group = groupId) }
                .onSuccess { events -> state = GroupEventsUiState(events = events, loading = false) }
                .onFailure { state = state.copy(loading = false) }
        }
    }
}
