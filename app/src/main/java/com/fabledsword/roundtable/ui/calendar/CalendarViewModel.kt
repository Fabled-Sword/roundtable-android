package com.fabledsword.roundtable.ui.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.events.EventsRepository
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.nav.Calendar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CalendarUiState(
    val events: List<EventSummary> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

/** Upcoming events (now → +1yr), agenda-style. [groupId] (from the route) scopes
 *  to one group's events; null is the community calendar. */
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repository: EventsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val groupId: String? = savedStateHandle.toRoute<Calendar>().groupId

    private val stateFlow = MutableStateFlow(CalendarUiState(loading = true))
    val state: StateFlow<CalendarUiState> = stateFlow.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            stateFlow.update { it.copy(loading = it.events.isEmpty(), error = null) }
            runCatching { repository.list(group = groupId) }
                .onSuccess { items ->
                    stateFlow.update { it.copy(events = items, loading = false, error = null) }
                }
                .onFailure {
                    stateFlow.update { it.copy(loading = false, error = CALENDAR_ERROR) }
                }
        }
    }

    private companion object {
        const val CALENDAR_ERROR = "Couldn't load events. Pull down to try again."
    }
}
