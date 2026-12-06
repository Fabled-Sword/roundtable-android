package com.fabledsword.roundtable.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.events.EventsRepository
import com.fabledsword.roundtable.models.wire.CreateEventInput
import com.fabledsword.roundtable.models.wire.EventDetail
import com.fabledsword.roundtable.models.wire.EventUpdate
import com.fabledsword.roundtable.nav.CreateEvent
import com.fabledsword.roundtable.util.DEFAULT_DURATION_MIN
import com.fabledsword.roundtable.util.RepeatSpec
import com.fabledsword.roundtable.util.allDayIso
import com.fabledsword.roundtable.util.durationMinutesOf
import com.fabledsword.roundtable.util.isoToLocalDate
import com.fabledsword.roundtable.util.isoToLocalTime
import com.fabledsword.roundtable.util.parseRepeat
import com.fabledsword.roundtable.util.plusMinutesIso
import com.fabledsword.roundtable.util.repeatCountValue
import com.fabledsword.roundtable.util.repeatFreqWire
import com.fabledsword.roundtable.util.repeatIntervalValue
import com.fabledsword.roundtable.util.repeatUntilIso
import com.fabledsword.roundtable.util.timedStartIso
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/** The new-event / edit-event form: title, all-day or a timed start + duration,
 *  plus location and details. Recurrence editing lands in a later slice — editing
 *  here preserves the event's existing repeat rule. */
data class EventDraft(
    val title: String = "",
    val allDay: Boolean = false,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val durationMinutes: Int = DEFAULT_DURATION_MIN,
    val location: String = "",
    val description: String = "",
    val repeat: RepeatSpec = RepeatSpec(),
)

private data class Bounds(val startsAt: String, val endsAt: String?)

@HiltViewModel
class CreateEventViewModel @Inject constructor(
    private val repository: EventsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<CreateEvent>()
    private val groupId: String? = route.groupId
    val editEventId: String? = route.eventId
    val isEdit: Boolean = editEventId != null

    var draft by mutableStateOf(EventDraft())
        private set
    var submitting by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        if (editEventId != null) prefill(editEventId)
    }

    val canSubmit: Boolean
        get() = draft.title.isNotBlank() && draft.date != null && (draft.allDay || draft.time != null)

    fun update(block: (EventDraft) -> EventDraft) {
        draft = block(draft)
    }

    private fun prefill(id: String) {
        viewModelScope.launch {
            runCatching { repository.get(id) }.onSuccess { draft = draftFrom(it) }
        }
    }

    fun submit(onDone: () -> Unit) {
        if (submitting || !canSubmit) return
        val bounds = bounds() ?: return
        submitting = true
        error = null
        viewModelScope.launch {
            runCatching {
                val id = editEventId
                if (id == null) repository.create(createInput(bounds)) else repository.update(id, updateInput(bounds))
            }.onSuccess { onDone() }
                .onFailure {
                    submitting = false
                    error = SAVE_ERROR
                }
        }
    }

    private fun bounds(): Bounds? {
        val date = draft.date ?: return null
        return if (draft.allDay) Bounds(allDayIso(date), null) else timedBounds(date)
    }

    private fun timedBounds(date: LocalDate): Bounds? {
        val time = draft.time ?: return null
        val start = timedStartIso(date, time)
        return Bounds(start, plusMinutesIso(start, draft.durationMinutes))
    }

    private fun createInput(bounds: Bounds) =
        CreateEventInput(
            title = draft.title.trim(),
            startsAt = bounds.startsAt,
            endsAt = bounds.endsAt,
            allDay = draft.allDay,
            location = draft.location.trim().ifBlank { null },
            description = draft.description.trim().ifBlank { null },
            groupId = groupId,
            repeatFreq = draft.repeat.freq?.name,
            repeatInterval = repeatIntervalValue(draft.repeat),
            repeatUntil = repeatUntilIso(draft.repeat),
            repeatCount = repeatCountValue(draft.repeat),
        )

    private fun updateInput(bounds: Bounds) =
        EventUpdate(
            title = draft.title.trim(),
            startsAt = bounds.startsAt,
            endsAt = bounds.endsAt,
            allDay = draft.allDay,
            location = draft.location.trim(),
            description = draft.description.trim(),
            repeatFreq = repeatFreqWire(draft.repeat),
            repeatInterval = repeatIntervalValue(draft.repeat),
            repeatUntil = repeatUntilIso(draft.repeat),
            repeatCount = repeatCountValue(draft.repeat),
        )

    private fun draftFrom(event: EventDetail) =
        EventDraft(
            title = event.title,
            allDay = event.allDay,
            date = isoToLocalDate(event.startsAt, event.allDay),
            time = if (event.allDay) null else isoToLocalTime(event.startsAt),
            durationMinutes = durationMinutesOf(event.startsAt, event.endsAt),
            location = event.location.orEmpty(),
            description = event.description.orEmpty(),
            repeat = parseRepeat(event.recurrence),
        )

    private companion object {
        const val SAVE_ERROR = "Couldn't save the event. Check the fields and try again."
    }
}
