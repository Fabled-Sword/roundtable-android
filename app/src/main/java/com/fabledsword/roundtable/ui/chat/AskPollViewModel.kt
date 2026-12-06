package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.models.wire.PollDateChoice
import com.fabledsword.roundtable.models.wire.PollDraft
import com.fabledsword.roundtable.models.wire.datedPollOptions
import com.fabledsword.roundtable.models.wire.plainPollOptions
import com.fabledsword.roundtable.nav.AskPoll
import com.fabledsword.roundtable.util.allDayIso
import com.fabledsword.roundtable.util.timedStartIso
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

// Mirrors polls/service.py::parse_poll_spec. Enforced here so the form doesn't
// offer an action the server will bounce.
const val MIN_POLL_OPTIONS = 2
const val MAX_POLL_OPTIONS = 10
const val POLL_OPTION_MAX = 100
const val POLL_QUESTION_MAX = 280

/** How long voting stays open. Presets rather than a date-time picker: the
 *  answer is nearly always "a few hours" or "a day", and every one of these is
 *  in the future by construction, which the server requires. */
enum class PollDuration(val hours: Long, val label: String) {
    HOUR(1, "In an hour"),
    SIX_HOURS(6, "In 6 hours"),
    DAY(24, "Tomorrow"),
    THREE_DAYS(72, "In 3 days"),
    WEEK(168, "In a week"),
}

/** The hour a new candidate date starts at: polls about a day are mostly
 *  about an evening. */
const val POLL_DEFAULT_HOUR = 19

/** One candidate date as the form holds it: nothing is picked until the
 *  member picks it. */
data class PollDateInput(
    val date: LocalDate? = null,
    val time: LocalTime = LocalTime.of(POLL_DEFAULT_HOUR, 0),
    val note: String = "",
)

data class AskPollUiState(
    val question: String = "",
    val options: List<String> = listOf("", ""),
    // A scheduling poll: the options are candidate dates, which is what lets
    // the winner become a calendar event once the poll has closed.
    val dated: Boolean = false,
    val allDay: Boolean = false,
    val dateOptions: List<PollDateInput> = listOf(PollDateInput(), PollDateInput()),
    val duration: PollDuration = PollDuration.DAY,
    val multipleChoice: Boolean = false,
    val sending: Boolean = false,
    val error: String? = null,
) {
    val filledOptions: List<String> get() = options.map { it.trim() }.filter { it.isNotEmpty() }

    /** Picked dates, as the server takes them. An all-day date is UTC midnight
     *  so the day can't move between zones; a timed one is the wall clock read
     *  in this device's zone. */
    val filledDates: List<PollDateChoice>
        get() = dateOptions.mapNotNull { input ->
            val date = input.date ?: return@mapNotNull null
            PollDateChoice(
                startsAt = if (allDay) allDayIso(date) else timedStartIso(date, input.time),
                allDay = allDay,
                note = input.note.trim(),
            )
        }

    val optionCount: Int get() = if (dated) dateOptions.size else options.size

    val canSend: Boolean
        get() {
            val filled = if (dated) filledDates.size else filledOptions.size
            return question.isNotBlank() && filled >= MIN_POLL_OPTIONS && !sending
        }
}

/** Composing a poll to ask in a channel.
 *
 *  Asking pins the message server-side, and the pin lapses on its own a while
 *  after voting closes — which is why the closing time is a required field here
 *  rather than an optional refinement.
 */
@HiltViewModel
class AskPollViewModel @Inject constructor(
    private val chat: ChatRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val roomId: String = savedStateHandle.toRoute<AskPoll>().roomId

    var state by mutableStateOf(AskPollUiState())
        private set

    fun onQuestionChange(value: String) {
        state = state.copy(question = value.take(POLL_QUESTION_MAX), error = null)
    }

    fun onOptionChange(index: Int, value: String) {
        val next = state.options.toMutableList()
        next[index] = value.take(POLL_OPTION_MAX)
        state = state.copy(options = next, error = null)
    }

    fun addOption() {
        if (state.optionCount >= MAX_POLL_OPTIONS) return
        state = if (state.dated) {
            // Candidate dates for one thing are usually at the same hour, so
            // the new row starts at the last row's time.
            val time = state.dateOptions.lastOrNull()?.time ?: PollDateInput().time
            state.copy(dateOptions = state.dateOptions + PollDateInput(time = time))
        } else {
            state.copy(options = state.options + "")
        }
    }

    fun removeOption(index: Int) {
        if (state.optionCount <= MIN_POLL_OPTIONS) return
        state = if (state.dated) {
            state.copy(dateOptions = state.dateOptions.filterIndexed { i, _ -> i != index })
        } else {
            state.copy(options = state.options.filterIndexed { i, _ -> i != index })
        }
    }

    fun onDatedChange(value: Boolean) {
        state = state.copy(dated = value, error = null)
    }

    fun onAllDayChange(value: Boolean) {
        state = state.copy(allDay = value)
    }

    fun onDateOptionChange(index: Int, transform: (PollDateInput) -> PollDateInput) {
        val next = state.dateOptions.toMutableList()
        next[index] = transform(next[index]).let { it.copy(note = it.note.take(POLL_OPTION_MAX)) }
        state = state.copy(dateOptions = next, error = null)
    }

    fun onDurationChange(duration: PollDuration) {
        state = state.copy(duration = duration)
    }

    fun onMultipleChoiceChange(value: Boolean) {
        state = state.copy(multipleChoice = value)
    }

    fun send(onDone: () -> Unit) {
        if (!state.canSend) return
        viewModelScope.launch {
            state = state.copy(sending = true, error = null)
            val draft = PollDraft(
                options = if (state.dated) {
                    datedPollOptions(state.filledDates)
                } else {
                    plainPollOptions(state.filledOptions)
                },
                // Computed at submit, not at open: a form left sitting for an
                // hour would otherwise send a closing time that has already gone.
                closesAt = Instant.now().plus(state.duration.hours, ChronoUnit.HOURS).toString(),
                multipleChoice = state.multipleChoice,
            )
            runCatching { chat.send(roomId, state.question.trim(), poll = draft) }
                .onSuccess {
                    state = state.copy(sending = false)
                    onDone()
                }
                .onFailure { state = state.copy(sending = false, error = SEND_ERROR) }
        }
    }

    private companion object {
        const val SEND_ERROR = "Couldn't ask that. Try again."
    }
}
