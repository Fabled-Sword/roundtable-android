package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.util.DURATION_PRESETS

/** How long a timed event runs, picked from the presets: a button showing the
 *  current length that opens the list. Used by the event form and by putting a
 *  poll's date on the calendar. */
@Composable
fun DurationField(minutes: Int, onSelect: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = DURATION_PRESETS.firstOrNull { it.first == minutes }?.second ?: "$minutes min"
    Box {
        OutlinedButton(shape = ButtonShape, onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Duration: $label")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DURATION_PRESETS.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        open = false
                    },
                )
            }
        }
    }
}
