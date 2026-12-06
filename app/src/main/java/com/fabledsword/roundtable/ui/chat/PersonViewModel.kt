package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.chat.ChatRoomsRepository
import com.fabledsword.roundtable.reports.ReportTarget
import com.fabledsword.roundtable.reports.ReportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/** What the person sheet knows while it is open. */
data class PersonUiState(
    /** Null until the server has answered; then the id of our own open report
     *  on this message, or null if we have not reported it. The sheet shows no
     *  report row at all until this is settled, so the row cannot change meaning
     *  under a thumb already on its way down. */
    val openReportId: String? = null,
    val reportKnown: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
)

/**
 * The person behind a message: opening a conversation with them, and the report
 * a member can file or take back.
 *
 * Its own model rather than more surface on ChatRoomViewModel, which is at
 * detekt's function ceiling — and the split is honest anyway: that one owns a
 * room's timeline, this one owns one interaction with one person and forgets it
 * the moment the sheet closes.
 */
@HiltViewModel
class PersonViewModel @Inject constructor(
    private val rooms: ChatRoomsRepository,
    private val reports: ReportsRepository,
) : ViewModel() {

    var state by mutableStateOf(PersonUiState())
        private set

    /** Called each time the sheet opens on a new message: forget the last
     *  person entirely, then ask whether we have already reported this one. */
    fun open(messageId: String?) {
        state = PersonUiState()
        if (messageId == null) return
        viewModelScope.launch {
            val existing = reports.openReport(ReportTarget.MESSAGE, messageId)
            state = state.copy(openReportId = existing?.id, reportKnown = true)
        }
    }

    /**
     * Open the conversation with [userId] and hand back the room.
     *
     * Find-or-create on the server: it returns the existing two-person room when
     * there is one, so this never leaves somebody with a second empty thread.
     */
    fun message(userId: String, onOpen: (roomId: String) -> Unit) {
        if (state.busy) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { rooms.createDm(userId) }
                .onSuccess { room ->
                    state = state.copy(busy = false)
                    onOpen(room.id)
                }
                .onFailure { state = state.copy(busy = false, error = "Couldn't open that conversation.") }
        }
    }

    /** File a report against [messageId]; [onFiled] closes the sheet. */
    fun report(messageId: String, category: String, note: String, onFiled: () -> Unit) {
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { reports.report(ReportTarget.MESSAGE, messageId, category, note) }
                .onSuccess {
                    state = state.copy(busy = false)
                    onFiled()
                }
                .onFailure { state = state.copy(busy = false, error = "Couldn't send that report.") }
        }
    }

    /** Take back the report we filed. [onDone] closes the sheet. */
    fun cancelReport(onDone: () -> Unit) {
        val id = state.openReportId ?: return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { reports.withdraw(id) }
                .onSuccess {
                    state = state.copy(busy = false, openReportId = null)
                    onDone()
                }
                .onFailure { state = state.copy(busy = false, error = withdrawError(it)) }
        }
    }
}

/** 409 means a moderator has already ruled on it — that record is not the
 *  reporter's to erase, and saying so is more use than "something went wrong". */
private fun withdrawError(cause: Throwable): String =
    if ((cause as? HttpException)?.code() == HTTP_CONFLICT) {
        "A moderator has already reviewed this report."
    } else {
        "Couldn't cancel that report."
    }

private const val HTTP_CONFLICT = 409
