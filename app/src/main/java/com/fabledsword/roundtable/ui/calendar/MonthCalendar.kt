package com.fabledsword.roundtable.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.WEEKDAY_LABELS
import com.fabledsword.roundtable.util.dayKeyOf
import com.fabledsword.roundtable.util.eventTimeLabel
import com.fabledsword.roundtable.util.fullDayLabel
import com.fabledsword.roundtable.util.monthGridDays
import com.fabledsword.roundtable.util.monthLabel
import java.time.LocalDate
import java.time.YearMonth

private const val MAX_DOTS = 3

private data class DayCellData(
    val date: LocalDate,
    val key: String,
    val inMonth: Boolean,
    val isToday: Boolean,
    val events: List<EventSummary>,
)

/** The calendar's Month view: a Sunday-start month grid with per-day event dots,
 *  month navigation, and the selected day's events listed below. Mirrors the web
 *  MonthGrid component. */
@Composable
fun MonthCalendar(
    onOpenEvent: (String, String?) -> Unit,
    viewModel: MonthCalendarViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val state = viewModel.state
    val cells = remember(state.cursor, state.eventsByDay) { buildCells(state) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MonthNav(
            cursor = state.cursor,
            onPrev = { viewModel.step(-1) },
            onToday = viewModel::goToday,
            onNext = { viewModel.step(1) },
        )
        WeekdayHeader()
        cells.chunked(WEEKDAY_LABELS.size).forEach { week ->
            WeekRow(week = week, selectedKey = viewModel.selectedKey, onSelect = viewModel::select)
        }
        if (state.loading) {
            Text(
                text = "Loading…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SelectedDayList(
            selectedKey = viewModel.selectedKey,
            events = state.eventsByDay[viewModel.selectedKey].orEmpty(),
            onOpenEvent = onOpenEvent,
        )
    }
}

private fun buildCells(state: MonthUiState): List<DayCellData> {
    val today = LocalDate.now()
    return monthGridDays(state.cursor).map { date ->
        val key = dayKeyOf(date)
        DayCellData(
            date = date,
            key = key,
            inMonth = YearMonth.from(date) == state.cursor,
            isToday = date == today,
            events = state.eventsByDay[key].orEmpty(),
        )
    }
}

@Composable
private fun MonthNav(cursor: YearMonth, onPrev: () -> Unit, onToday: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = monthLabel(cursor), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) {
                Icon(Icons.Outlined.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            TextButton(onClick = onToday) { Text("Today") }
            IconButton(onClick = onNext) {
                Icon(Icons.Outlined.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
    }
}

@Composable
private fun WeekdayHeader() {
    Row(modifier = Modifier.fillMaxWidth()) {
        WEEKDAY_LABELS.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WeekRow(week: List<DayCellData>, selectedKey: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        week.forEach { cell ->
            DayCell(
                cell = cell,
                selected = cell.key == selectedKey,
                onSelect = { onSelect(cell.key) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayCell(cell: DayCellData, selected: Boolean, onSelect: () -> Unit, modifier: Modifier) {
    val borderColor =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = modifier
            .height(56.dp)
            .border(width = 1.dp, color = borderColor, shape = MaterialTheme.shapes.extraSmall)
            .clickable(onClick = onSelect)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        DayNumber(day = cell.date.dayOfMonth, inMonth = cell.inMonth, isToday = cell.isToday)
        EventDots(count = cell.events.size)
    }
}

@Composable
private fun DayNumber(day: Int, inMonth: Boolean, isToday: Boolean) {
    val color = when {
        isToday -> MaterialTheme.colorScheme.onPrimary
        inMonth -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val boxModifier = if (isToday) {
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
    } else {
        Modifier.size(20.dp)
    }
    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        Text(text = "$day", style = MaterialTheme.typography.labelMedium, color = color)
    }
}

@Composable
private fun EventDots(count: Int) {
    if (count == 0) return
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(count.coerceAtMost(MAX_DOTS)) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun SelectedDayList(
    selectedKey: String,
    events: List<EventSummary>,
    onOpenEvent: (String, String?) -> Unit,
) {
    val date = remember(selectedKey) { runCatching { LocalDate.parse(selectedKey) }.getOrNull() }
    HorizontalDivider()
    Text(
        text = date?.let(::fullDayLabel) ?: "",
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 4.dp),
    )
    if (events.isEmpty()) {
        Text(
            text = "No events this day.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            events.forEach { event ->
                SelectedEventRow(event = event, onClick = { onOpenEvent(event.id, event.occurrenceStart) })
            }
        }
    }
}

@Composable
private fun SelectedEventRow(event: EventSummary, onClick: () -> Unit) {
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
            Text(
                text = if (event.recurrence != null) "${event.title}  ↻" else event.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
