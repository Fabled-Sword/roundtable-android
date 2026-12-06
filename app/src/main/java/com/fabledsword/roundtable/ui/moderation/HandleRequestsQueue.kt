package com.fabledsword.roundtable.ui.moderation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.HandleRequestItem
import com.fabledsword.roundtable.ui.common.EmptyState

/**
 * Members asking to be renamed. Admin only — see [HandleRequestsViewModel].
 *
 * Only PENDING requests are listed. Unlike reports and appeals there is no
 * settled view: a decided handle request has already changed the member's name
 * or not, and the outcome is visible on them rather than in a queue.
 */
@Composable
internal fun HandleRequestsQueue(viewModel: HandleRequestsViewModel = hiltViewModel()) {
    if (!viewModel.allowed) {
        QueueForbidden("handle changes")
        return
    }
    viewModel.rejecting?.let { request ->
        RejectDialog(
            handle = request.requestedHandle,
            onConfirm = { note -> viewModel.reject(request.id, note) },
            onDismiss = viewModel::cancelReject,
        )
    }
    Column(modifier = Modifier.fillMaxSize()) {
        viewModel.error?.let { QueueError(it, onDismiss = viewModel::dismissError) }
        if (viewModel.items.isEmpty() && !viewModel.loading) {
            EmptyState(
                icon = Icons.Outlined.AlternateEmail,
                title = "No handle requests",
                subtitle = "Members asking to be renamed will appear here.",
            )
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(viewModel.items, key = { it.id }) { request ->
                HandleRow(
                    request = request,
                    onApprove = { viewModel.approve(request.id) },
                    onReject = { viewModel.startReject(request) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun HandleRow(request: HandleRequestItem, onApprove: () -> Unit, onReject: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QueueByline(request.requester, request.createdAt)
        // Both handles, because the decision is a comparison. The current one
        // comes from the requester the server attached, not from the request.
        Text(
            text = "@${request.requester?.handle.orEmpty()} → @${request.requestedHandle}",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        request.note?.takeIf { it.isNotBlank() }?.let { note ->
            Text(text = note, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onApprove) { Text("Approve") }
            TextButton(onClick = onReject) {
                Text("Decline", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * Declining, with a reason the member reads.
 *
 * A dialog rather than a second button, because the note is the whole
 * difference between a refusal somebody can act on and one that just says no.
 * Optional, though — the server accepts a bare rejection, and forcing prose
 * would only produce "no".
 */
@Composable
private fun RejectDialog(handle: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Decline @$handle?") },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(NOTE_MAX) },
                label = { Text("Why (optional)") },
                supportingText = { Text("They'll see this.") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(note) }) {
                Text("Decline", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private const val NOTE_MAX = 300
