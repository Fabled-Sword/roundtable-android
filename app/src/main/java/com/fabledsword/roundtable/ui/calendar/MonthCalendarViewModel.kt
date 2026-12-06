package com.fabledsword.roundtable.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.events.EventsRepository
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.nav.Calendar
import com.fabledsword.roundtable.util.dayKeyOf
import com.fabledsword.roundtable.util.eventDayKeys
import com.fabledsword.roundtable.util.gridRange
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class MonthUiState(
    val cursor: YearMonth,
    val eventsByDay: Map<String, List<EventSummary>> = emptyMap(),
    val loading: Boolean = true,
)

/** The calendar's Month view: events for the visible 6-week grid, bucketed by day,
 *  with the cursor month + selected day. Reloads when the month changes. [groupId]
 *  (from the route) scopes to one group; null is the community calendar. */
@HiltViewModel
class MonthCalendarViewModel @Inject constructor(
    private val repository: EventsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val groupId: String? = savedStateHandle.toRoute<Calendar>().groupId

    var state by mutableStateOf(MonthUiState(cursor = YearMonth.now()))
        private set
    var selectedKey by mutableStateOf(dayKeyOf(LocalDate.now()))
        private set

    init {
        load()
    }

    fun select(key: String) {
        selectedKey = key
    }

    fun step(delta: Int) {
        state = state.copy(cursor = state.cursor.plusMonths(delta.toLong()))
        load()
    }

    fun goToday() {
        val today = LocalDate.now()
        selectedKey = dayKeyOf(today)
        state = state.copy(cursor = YearMonth.from(today))
        load()
    }

    fun load() {
        val (from, to) = gridRange(state.cursor)
        viewModelScope.launch {
            state = state.copy(loading = true)
            runCatching { repository.list(group = groupId, from = from, to = to) }
                .onSuccess { state = state.copy(eventsByDay = bucketByDay(it), loading = false) }
                .onFailure { state = state.copy(eventsByDay = emptyMap(), loading = false) }
        }
    }

    // Bucket events into calendar-day keys; a multi-day all-day event lands on
    // every day it spans. LinkedHashMap keeps the server's start-order per day.
    private fun bucketByDay(events: List<EventSummary>): Map<String, List<EventSummary>> {
        val map = LinkedHashMap<String, MutableList<EventSummary>>()
        for (event in events) {
            for (key in eventDayKeys(event.startsAt, event.endsAt, event.allDay)) {
                map.getOrPut(key) { mutableListOf() }.add(event)
            }
        }
        return map
    }
}
