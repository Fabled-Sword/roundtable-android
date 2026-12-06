package com.fabledsword.roundtable.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.DateField
import com.fabledsword.roundtable.ui.common.DurationField
import com.fabledsword.roundtable.ui.common.TimeField
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.formatInputDate
import com.fabledsword.roundtable.util.formatInputTime

/** The new-event form. Timed events pick a date + time + duration; all-day events
 *  pick just a date. Recurrence + editing arrive in a later slice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEventScreen(
    onCreated: () -> Unit,
    onCancel: () -> Unit,
    viewModel: CreateEventViewModel = hiltViewModel(),
) {
    Scaffold(
        topBar = {
            CreateEventTopBar(
                title = if (viewModel.isEdit) "Edit event" else "New event",
                submitting = viewModel.submitting,
                canSubmit = viewModel.canSubmit,
                onCancel = onCancel,
                onSave = { viewModel.submit(onCreated) },
            )
        },
    ) { padding ->
        CreateEventForm(
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateEventTopBar(
    title: String,
    submitting: Boolean,
    canSubmit: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    TopAppBar(
        colors = roundtableTopBarColors(),
        title = { Text(title) },
        navigationIcon = { BackButton(onCancel) },
        actions = {
            if (submitting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(20.dp),
                    strokeWidth = 2.dp,
                )
            } else {
                TextButton(onClick = onSave, enabled = canSubmit) { Text("Save") }
            }
        },
    )
}

@Composable
private fun CreateEventForm(viewModel: CreateEventViewModel, modifier: Modifier = Modifier) {
    val draft = viewModel.draft
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = draft.title,
            onValueChange = { title -> viewModel.update { it.copy(title = title) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            singleLine = true,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "All day", modifier = Modifier.weight(1f))
            Switch(
                checked = draft.allDay,
                onCheckedChange = { on -> viewModel.update { it.copy(allDay = on) } },
            )
        }
        DateField(label = draft.date?.let(::formatInputDate) ?: "Pick a date") { picked ->
            viewModel.update { it.copy(date = picked) }
        }
        if (!draft.allDay) {
            TimeField(label = draft.time?.let(::formatInputTime) ?: "Pick a start time") { picked ->
                viewModel.update { it.copy(time = picked) }
            }
            DurationField(minutes = draft.durationMinutes) { minutes ->
                viewModel.update { it.copy(durationMinutes = minutes) }
            }
        }
        OutlinedTextField(
            value = draft.location,
            onValueChange = { loc -> viewModel.update { it.copy(location = loc) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Location (optional)") },
            singleLine = true,
        )
        OutlinedTextField(
            value = draft.description,
            onValueChange = { desc -> viewModel.update { it.copy(description = desc) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Details (optional)") },
            maxLines = 4,
        )
        RepeatFields(spec = draft.repeat) { spec -> viewModel.update { it.copy(repeat = spec) } }
        viewModel.error?.let { message ->
            Text(text = message, color = MaterialTheme.colorScheme.error)
        }
    }
}
