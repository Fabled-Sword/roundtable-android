package com.fabledsword.roundtable.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.util.RepeatEnd
import com.fabledsword.roundtable.util.RepeatFreq
import com.fabledsword.roundtable.util.RepeatSpec
import com.fabledsword.roundtable.util.formatInputDate
import com.fabledsword.roundtable.util.pickedDate
import com.fabledsword.roundtable.util.repeatUnitLabel

private val FREQ_OPTIONS: List<RepeatFreq?> =
    listOf(null, RepeatFreq.DAILY, RepeatFreq.WEEKLY, RepeatFreq.MONTHLY, RepeatFreq.YEARLY)

/** Repeat picker shared by the create + edit forms — a frequency, an interval, and
 *  an end rule (never / on a date / after N times). Mirrors the web RepeatFields. */
@Composable
fun RepeatFields(spec: RepeatSpec, onChange: (RepeatSpec) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Repeats",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FreqDropdown(freq = spec.freq) { picked ->
            onChange(spec.copy(freq = picked))
        }
        if (spec.freq != null) {
            IntervalRow(spec = spec, onChange = onChange)
            EndsSection(spec = spec, onChange = onChange)
        }
    }
}

@Composable
private fun FreqDropdown(freq: RepeatFreq?, onSelect: (RepeatFreq?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(shape = ButtonShape, onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(freqLabel(freq))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            FREQ_OPTIONS.forEach { option ->
                DropdownMenuItem(
                    text = { Text(freqLabel(option)) },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun IntervalRow(spec: RepeatSpec, onChange: (RepeatSpec) -> Unit) {
    var text by remember(spec.interval) { mutableStateOf(spec.interval.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Every")
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter(Char::isDigit)
                text = digits
                digits.toIntOrNull()?.let { onChange(spec.copy(interval = it)) }
            },
            modifier = Modifier.width(88.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text(repeatUnitLabel(spec.freq))
    }
}

@Composable
private fun EndsSection(spec: RepeatSpec, onChange: (RepeatSpec) -> Unit) {
    Column {
        Text(
            text = "Ends",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EndOption(selected = spec.end == RepeatEnd.NEVER, label = "Never") {
            onChange(spec.copy(end = RepeatEnd.NEVER))
        }
        EndOption(selected = spec.end == RepeatEnd.UNTIL, label = "On") {
            onChange(spec.copy(end = RepeatEnd.UNTIL))
        }
        UntilDateButton(spec = spec, onChange = onChange)
        EndOption(selected = spec.end == RepeatEnd.COUNT, label = "After") {
            onChange(spec.copy(end = RepeatEnd.COUNT))
        }
        CountField(spec = spec, onChange = onChange)
    }
}

@Composable
private fun EndOption(selected: Boolean, label: String, onSelect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UntilDateButton(spec: RepeatSpec, onChange: (RepeatSpec) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val enabled = spec.end == RepeatEnd.UNTIL
    OutlinedButton(
        shape = ButtonShape,
        onClick = { show = true },
        enabled = enabled,
        modifier = Modifier.padding(start = 40.dp).fillMaxWidth(),
    ) {
        Text(spec.until?.let(::formatInputDate) ?: "Pick an end date")
    }
    if (show) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(spec.copy(until = pickedDate(it))) }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
private fun CountField(spec: RepeatSpec, onChange: (RepeatSpec) -> Unit) {
    var text by remember(spec.count) { mutableStateOf(spec.count.toString()) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(start = 40.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter(Char::isDigit)
                text = digits
                digits.toIntOrNull()?.let { onChange(spec.copy(count = it)) }
            },
            modifier = Modifier.width(96.dp),
            enabled = spec.end == RepeatEnd.COUNT,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Text("times")
    }
}

private fun freqLabel(freq: RepeatFreq?): String = when (freq) {
    null -> "Does not repeat"
    RepeatFreq.DAILY -> "Daily"
    RepeatFreq.WEEKLY -> "Weekly"
    RepeatFreq.MONTHLY -> "Monthly"
    RepeatFreq.YEARLY -> "Yearly"
}
