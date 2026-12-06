package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabledsword.roundtable.ui.common.Muted
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.eventWhenLabel

private const val PREVIEW_LIMIT = 3

/** Inline "Events" block on a group's detail page (members only): the next few
 *  upcoming events, a shortcut to create one, and a link to the full group
 *  calendar. Mirrors the web GroupView's <EventList :group-id>. */
@Composable
fun GroupEventsSection(
    onOpenEvent: (String, String?) -> Unit,
    onNewEvent: () -> Unit,
    onSeeAll: () -> Unit,
    viewModel: GroupEventsViewModel = hiltViewModel(),
) {
    // Refresh on return so a newly created / edited event shows up.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val state = viewModel.state
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Events", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = onNewEvent) { Text("New event") }
        }
        when {
            state.loading && state.events.isEmpty() -> Muted("Loading…")
            state.events.isEmpty() -> Muted("No upcoming events.")
            else -> GroupEventList(events = state.events, onOpenEvent = onOpenEvent, onSeeAll = onSeeAll)
        }
    }
}

@Composable
private fun GroupEventList(
    events: List<EventSummary>,
    onOpenEvent: (String, String?) -> Unit,
    onSeeAll: () -> Unit,
) {
    events.take(PREVIEW_LIMIT).forEach { event ->
        GroupEventRow(event = event, onClick = { onOpenEvent(event.id, event.occurrenceStart) })
    }
    if (events.size > PREVIEW_LIMIT) {
        TextButton(onClick = onSeeAll) { Text("See all ${events.size} events") }
    }
}

@Composable
private fun GroupEventRow(event: EventSummary, onClick: () -> Unit) {
    OutlinedCard(
        colors = glassCardColors(),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = if (event.recurrence != null) "${event.title}  ↻" else event.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = eventWhenLabel(event.startsAt, event.endsAt, event.allDay),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

