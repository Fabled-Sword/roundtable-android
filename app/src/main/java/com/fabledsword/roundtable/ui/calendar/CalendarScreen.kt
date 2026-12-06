package com.fabledsword.roundtable.ui.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.ui.common.ActionFab
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.eventDayKey
import com.fabledsword.roundtable.util.eventDayLabel
import com.fabledsword.roundtable.util.eventTimeLabel

/**
 * Upcoming-events agenda grouped by day, with a month grid behind a toggle.
 *
 * Two screens wearing one composable, and the top bar is where that shows. The
 * COMMUNITY calendar is a drawer destination like Conversations or Groups, so it
 * wears the drawer's header, with no back arrow, because nothing is behind it. A
 * GROUP's calendar is genuinely a detail view pushed from that group, and its
 * back arrow goes somewhere: back to the group.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    header: HeaderActions,
    onBack: () -> Unit,
    onCreateEvent: () -> Unit,
    onOpenEvent: (String, String?) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Reload on return so a new RSVP / event is reflected.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    Scaffold(
        topBar = {
            if (viewModel.groupId == null) {
                RoundtableTopBar(title = "Calendar", actions = header)
            } else {
                TopAppBar(
                    colors = roundtableTopBarColors(),
                    title = { Text("Group events") },
                    navigationIcon = { BackButton(onBack) },
                )
            }
        },
        floatingActionButton = {
            ActionFab(label = "New event", onClick = onCreateEvent)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            var view by rememberSaveable { mutableStateOf(CalendarView.AGENDA) }
            CalendarViewToggle(view = view, onSelect = { view = it })
            when (view) {
                CalendarView.AGENDA -> AgendaPane(state, viewModel::load, onOpenEvent)
                CalendarView.MONTH -> MonthCalendar(onOpenEvent = onOpenEvent)
            }
        }
    }
}

/** The calendar's two views: an upcoming-events agenda or a month grid. */
enum class CalendarView { AGENDA, MONTH }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarViewToggle(view: CalendarView, onSelect: (CalendarView) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        CalendarView.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = view == option,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = CalendarView.entries.size),
            ) {
                Text(if (option == CalendarView.AGENDA) "Agenda" else "Month")
            }
        }
    }
}

@Composable
private fun AgendaPane(
    state: CalendarUiState,
    onReload: () -> Unit,
    onOpenEvent: (String, String?) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val error = state.error
        when {
            state.loading && state.events.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
            error != null && state.events.isEmpty() -> CalendarError(error, onReload)
            state.events.isEmpty() -> EmptyState(
                icon = Icons.Outlined.Event,
                title = "No upcoming events",
                subtitle = "Nothing on the calendar yet.",
            )
            else -> EventAgenda(state.events, onOpenEvent)
        }
    }
}

// Events arrive already sorted by start; LinkedHashMap keeps that order per day.
private fun groupByDay(events: List<EventSummary>): List<Pair<String, List<EventSummary>>> {
    val byKey = LinkedHashMap<String, MutableList<EventSummary>>()
    for (event in events) {
        byKey.getOrPut(eventDayKey(event.startsAt, event.allDay)) { mutableListOf() }.add(event)
    }
    return byKey.values.map { day ->
        eventDayLabel(day.first().startsAt, day.first().allDay) to day
    }
}

@Composable
private fun EventAgenda(events: List<EventSummary>, onOpenEvent: (String, String?) -> Unit) {
    val groups = remember(events) { groupByDay(events) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Bottom inset so the "New event" FAB doesn't cover the last row.
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        groups.forEach { (label, dayEvents) ->
            item(key = "head:$label") {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(dayEvents, key = { "${it.id}:${it.occurrenceStart ?: ""}" }) { event ->
                EventRow(event = event, onClick = { onOpenEvent(event.id, event.occurrenceStart) })
            }
        }
    }
}

@Composable
private fun EventRow(event: EventSummary, onClick: () -> Unit) {
    OutlinedCard(
        colors = glassCardColors(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (event.allDay) "All day" else eventTimeLabel(event.startsAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(64.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (event.recurrence != null) "${event.title}  ↻" else event.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                event.location?.takeIf { it.isNotBlank() }?.let { location ->
                    Text(
                        text = location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (event.rsvpCounts.going > 0) {
                Text(
                    text = "${event.rsvpCounts.going} going",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CalendarError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}
