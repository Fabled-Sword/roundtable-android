package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.feed.pollOptionLabel
import com.fabledsword.roundtable.feed.pollWinner
import com.fabledsword.roundtable.models.wire.PollOptionSummary
import com.fabledsword.roundtable.models.wire.PollPromoteRequest
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.ui.common.DurationField
import com.fabledsword.roundtable.ui.promote.TITLE_MAX
import com.fabledsword.roundtable.util.DEFAULT_DURATION_MIN

private const val LOCATION_MAX = 200

/**
 * The last step of deciding a date: the closed poll's chosen date becomes a
 * real calendar event, so nobody re-enters it. It starts on the date with the
 * most votes, and the asker may pick another, since they know things the vote
 * doesn't. An all-day date has no length to ask for.
 *
 * [onSubmit] sends the request and calls back whether it worked; the dialog
 * stays open to say so when it didn't.
 */
@Composable
internal fun PollToEventDialog(
    poll: PollSummary,
    titleSeed: String,
    onDismiss: () -> Unit,
    onSubmit: (request: PollPromoteRequest, onDone: (Boolean) -> Unit) -> Unit,
) {
    val form = remember(poll.id) { PromoteForm(poll, titleSeed) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Put it on the calendar") },
        text = { PromoteFields(form) },
        confirmButton = {
            TextButton(
                enabled = form.request() != null && !form.saving,
                onClick = {
                    form.request()?.let { request ->
                        form.saving = true
                        form.failed = false
                        onSubmit(request) { ok ->
                            form.saving = false
                            form.failed = !ok
                        }
                    }
                },
            ) { Text(if (form.saving) "Adding…" else "Add to calendar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** What the asker has filled in so far. Starts on the most-voted date and the
 *  poll's question as the title. */
private class PromoteForm(poll: PollSummary, titleSeed: String) {
    val dated = poll.options.filter { it.startsAt != null }
    val winnerId = pollWinner(poll)?.id
    var optionId by mutableStateOf(winnerId)
    var title by mutableStateOf(titleSeed.take(TITLE_MAX))
    var duration by mutableStateOf(DEFAULT_DURATION_MIN)
    var location by mutableStateOf("")
    var saving by mutableStateOf(false)
    var failed by mutableStateOf(false)

    val chosen: PollOptionSummary? get() = dated.firstOrNull { it.id == optionId }

    /** The request to send, or null until a date is chosen and the event has a
     *  name. An all-day date sends no length. */
    fun request(): PollPromoteRequest? {
        val option = chosen
        if (option == null || title.isBlank()) return null
        return PollPromoteRequest(
            title = title.trim(),
            optionId = option.id,
            durationMinutes = if (option.allDay) 0 else duration,
            location = location.trim().ifEmpty { null },
        )
    }
}

@Composable
private fun PromoteFields(form: PromoteForm) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            form.dated.forEach { option ->
                DateChoice(option, isWinner = option.id == form.winnerId, selected = option.id == form.optionId) {
                    form.optionId = option.id
                }
            }
        }
        OutlinedTextField(
            value = form.title,
            onValueChange = { form.title = it.take(TITLE_MAX) },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (form.chosen?.allDay == false) {
            DurationField(minutes = form.duration) { form.duration = it }
        }
        OutlinedTextField(
            value = form.location,
            onValueChange = { form.location = it.take(LOCATION_MAX) },
            label = { Text("Where (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (form.failed) {
            Text("Couldn't add that to the calendar. Try again.", color = MaterialTheme.colorScheme.error)
        }
    }
}

/** One candidate date: its label, its votes, and which one won. */
@Composable
private fun DateChoice(option: PollOptionSummary, isWinner: Boolean, selected: Boolean, onSelect: () -> Unit) {
    val votes = if (option.votes == 1) "1 vote" else "${option.votes} votes"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(pollOptionLabel(option), style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (isWinner) "$votes · most votes" else votes,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
