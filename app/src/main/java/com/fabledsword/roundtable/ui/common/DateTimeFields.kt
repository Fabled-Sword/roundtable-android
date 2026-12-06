package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.util.DEFAULT_HOUR
import com.fabledsword.roundtable.util.pickedDate
import java.time.LocalDate
import java.time.LocalTime

/** A button showing [label] that opens a date picker. The day picked is a
 *  calendar date with no zone, the same value an all-day event stores. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, modifier: Modifier = Modifier.fillMaxWidth(), onPick: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(shape = ButtonShape, onClick = { show = true }, modifier = modifier) { Text(label) }
    if (show) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onPick(pickedDate(it)) }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}

/** A button showing [label] that opens a clock, starting at [initial]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    initial: LocalTime = LocalTime.of(DEFAULT_HOUR, 0),
    onPick: (LocalTime) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    OutlinedButton(shape = ButtonShape, onClick = { show = true }, modifier = modifier) { Text(label) }
    if (show) {
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute)
        AlertDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    onPick(LocalTime.of(state.hour, state.minute))
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } },
            text = { TimePicker(state = state) },
        )
    }
}
