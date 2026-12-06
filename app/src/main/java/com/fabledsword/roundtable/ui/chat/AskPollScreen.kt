package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.DateField
import com.fabledsword.roundtable.ui.common.TimeField
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.formatInputDate
import com.fabledsword.roundtable.util.formatInputTime

/**
 * Asking the channel a question.
 *
 * A closing time is a required field, not a refinement: asking pins the message
 * so nobody misses it, and a pin with no clock squats forever. The pin outlives
 * the close by a window the operator sets, so the answer is seen by people who
 * never opened the poll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskPollScreen(
    onBack: () -> Unit,
    onAsked: () -> Unit,
    viewModel: AskPollViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Ask the channel") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.question,
                onValueChange = viewModel::onQuestionChange,
                label = { Text("Question") },
                placeholder = { Text("What are we deciding?") },
                modifier = Modifier.fillMaxWidth(),
            )
            AskPollOptions(state, viewModel)
            ClosesAtPicker(state.duration, viewModel::onDurationChange)
            SwitchRow("Allow more than one answer", state.multipleChoice, viewModel::onMultipleChoiceChange)
            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                shape = ButtonShape,
                onClick = { viewModel.send(onAsked) },
                enabled = state.canSend,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.sending) "Asking…" else "Ask")
            }
        }
    }
}

/** The options, as plain choices or as candidate dates. A poll about dates can
 *  end on the calendar; a poll about anything else can't. */
@Composable
private fun AskPollOptions(state: AskPollUiState, viewModel: AskPollViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SwitchRow("Pick a date", state.dated, viewModel::onDatedChange)
        if (state.dated) {
            SwitchRow("All day", state.allDay, viewModel::onAllDayChange)
            DateOptionFields(
                options = state.dateOptions,
                allDay = state.allDay,
                onChange = viewModel::onDateOptionChange,
                onRemove = viewModel::removeOption,
                onAdd = viewModel::addOption,
            )
        } else {
            OptionFields(
                options = state.options,
                onChange = viewModel::onOptionChange,
                onRemove = viewModel::removeOption,
                onAdd = viewModel::addOption,
            )
        }
        if (state.dated) {
            Text(
                text = "Once it closes, the winning date can become a calendar event.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OptionFields(
    options: List<String>,
    onChange: (Int, String) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, value ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { onChange(index, it) },
                    label = { Text("Option ${index + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                // Below the minimum there is nothing to remove — a poll with one
                // option is a statement.
                if (options.size > MIN_POLL_OPTIONS) {
                    IconButton(onClick = { onRemove(index) }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove option ${index + 1}",
                        )
                    }
                }
            }
        }
        if (options.size < MAX_POLL_OPTIONS) {
            TextButton(onClick = onAdd) { Text("Add option") }
        }
    }
}

@Composable
private fun DateOptionFields(
    options: List<PollDateInput>,
    allDay: Boolean,
    onChange: (Int, (PollDateInput) -> PollDateInput) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        options.forEachIndexed { index, option ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DateField(
                        label = option.date?.let(::formatInputDate) ?: "Date ${index + 1}",
                        modifier = Modifier.weight(1f),
                    ) { picked -> onChange(index) { it.copy(date = picked) } }
                    if (!allDay) {
                        TimeField(
                            label = formatInputTime(option.time),
                            modifier = Modifier.weight(1f),
                            initial = option.time,
                        ) { picked -> onChange(index) { it.copy(time = picked) } }
                    }
                    if (options.size > MIN_POLL_OPTIONS) {
                        IconButton(onClick = { onRemove(index) }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove date ${index + 1}",
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = option.note,
                    onValueChange = { note -> onChange(index) { it.copy(note = note) } },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (options.size < MAX_POLL_OPTIONS) {
            TextButton(onClick = onAdd) { Text("Add a date") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClosesAtPicker(selected: PollDuration, onSelect: (PollDuration) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Voting closes", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PollDuration.entries.forEach { duration ->
                FilterChip(
                    selected = duration == selected,
                    onClick = { onSelect(duration) },
                    label = { Text(duration.label) },
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}
