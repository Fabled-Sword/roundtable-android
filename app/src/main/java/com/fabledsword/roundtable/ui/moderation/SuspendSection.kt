package com.fabledsword.roundtable.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.ModerationState
import com.fabledsword.roundtable.ui.common.SuspensionCitationCard
import com.fabledsword.roundtable.util.absoluteTime

/**
 * Suspending a member, on their own profile.
 *
 * Sits beside BlockSection, and the pairing is the point: blocking is personal
 * and reversible by you alone, suspending is the community acting. Same place,
 * because both answer "this person, and what I do about them" — and deliberately
 * not the same weight.
 *
 * Absent entirely without `moderate_users`, and absent on your own profile —
 * the server refuses both, and a control that only ever refuses is worse than no
 * control.
 */
@Composable
internal fun SuspendSection(
    userId: String,
    displayName: String,
    isSelf: Boolean,
    viewModel: SuspendViewModel = hiltViewModel(),
) {
    if (!viewModel.allowed || isSelf) return
    LaunchedEffect(userId) { viewModel.load(userId) }
    val state = viewModel.state ?: return
    if (viewModel.asking) {
        // No report to cite from here: a profile is where a moderator arrives
        // when they saw something themselves. The dialog says so out loud.
        SuspendDialog(
            displayName = displayName,
            citesReport = false,
            onConfirm = { reason, days -> viewModel.suspend(userId, reason, days) },
            onDismiss = viewModel::cancel,
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (state.suspended) SuspendedDetails(state)
        viewModel.error?.let { QueueError(it, onDismiss = viewModel::dismissError) }
        TextButton(
            onClick = { if (state.suspended) viewModel.lift(userId) else viewModel.ask() },
            enabled = !viewModel.busy,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(
                text = if (state.suspended) "Lift suspension" else "Suspend $displayName…",
                color = if (state.suspended) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
    }
}

/**
 * What is in force, why, and what it answered.
 *
 * Its own composable rather than an inline block: this is the half a moderator
 * reads before deciding anything, and the half that keeps growing as the record
 * learns to explain itself.
 */
@Composable
private fun SuspendedDetails(state: ModerationState) {
    Text(
        text = "Suspended",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    // An indefinite suspension has a start and no end. Saying so beats a
    // blank, which reads as missing data.
    val ends = if (state.indefinite) {
        "no end date"
    } else {
        // Absolute: a relative age measures how long AGO, so a future instant
        // would land in its "now" arm and read "until now".
        "until ${absoluteTime(state.suspendedUntil.orEmpty())}"
    }
    Text(
        text = state.suspensionReason.orEmpty().ifBlank { "No reason recorded" } + " · " + ends,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    // What it answered — and, when it answered nothing, that. A moderator
    // reading another moderator's work is the reader this line exists for.
    SuspensionCitationCard(
        cited = state.cited,
        emptyLabel = "No report was cited for this suspension.",
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/**
 * The reason, and how long for.
 *
 * The reason is REQUIRED — the server refuses without one (400
 * `reason_required`), and so it should: a suspension nobody can explain is one
 * nobody can appeal fairly, and the appeal queue is where it comes back.
 *
 * Days are optional and blank means indefinite, which is the heavier choice, so
 * it is the one that takes no typing — said plainly rather than left to be
 * inferred from an empty box.
 *
 * [citesReport] decides which sentence the moderator reads before committing.
 * An uncited suspension is allowed; it is never allowed to be QUIETLY uncited,
 * and the moderator making one is the first person who should be told.
 */
@Composable
internal fun SuspendDialog(
    displayName: String,
    citesReport: Boolean,
    onConfirm: (String, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var days by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Suspend $displayName?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(REASON_MAX) },
                    label = { Text("Reason") },
                    supportingText = { Text("They see this, and can appeal it.") },
                )
                OutlinedTextField(
                    value = days,
                    onValueChange = { days = it.filter(Char::isDigit).take(DAYS_DIGITS) },
                    label = { Text("Days") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = { Text("Leave blank to suspend indefinitely.") },
                )
                Text(
                    text = if (citesReport) {
                        "This cites the report you opened it from, and closes that report."
                    } else {
                        "No report is cited. Suspensions raised from a report are easier " +
                            "to review and to appeal — this one is marked as citing none."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason, days.toIntOrNull()) },
                enabled = reason.isNotBlank(),
            ) {
                Text("Suspend", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private const val REASON_MAX = 500
private const val DAYS_DIGITS = 4
