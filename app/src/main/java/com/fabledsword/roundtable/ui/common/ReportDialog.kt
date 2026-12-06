package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp

/** Pick a report category (+ optional note) and file a report. [onSubmit] gets
 *  (category, note). Categories mirror the server's REPORT_CATEGORIES. */
@Composable
fun ReportDialog(
    onSubmit: (category: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var category by remember { mutableStateOf(REPORT_CATEGORIES.first()) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report content") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                REPORT_CATEGORIES.forEach { option ->
                    ReportCategoryRow(
                        label = reportLabel(option),
                        selected = category == option,
                        onSelect = { category = option },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Add a note (optional)") },
                    maxLines = 3,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSubmit(category, note) }) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ReportCategoryRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun reportLabel(category: String): String = category.replaceFirstChar { it.uppercase() }

private val REPORT_CATEGORIES = listOf("spam", "harassment", "inappropriate", "misinformation", "other")
