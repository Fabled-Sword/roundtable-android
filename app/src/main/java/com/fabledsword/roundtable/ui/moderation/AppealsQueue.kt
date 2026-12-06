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
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.AppealItem
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.SuspensionCitationCard

/**
 * Suspended members asking to be let back in.
 *
 * Two separate acts, drawn separately on purpose — see [AppealsViewModel].
 * "Let them back in" changes the member's state; "Close" only ends the
 * conversation. A single button would quietly pick one of those for the
 * moderator.
 */
@Composable
internal fun AppealsQueue(viewModel: AppealsViewModel = hiltViewModel()) {
    if (!viewModel.allowed) {
        QueueForbidden("appeals")
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        QueueScope(viewModel.showingOpen, settledLabel = "Closed", onSelect = viewModel::showOpen)
        viewModel.error?.let { QueueError(it, onDismiss = viewModel::dismissError) }
        if (viewModel.items.isEmpty() && !viewModel.loading) {
            EmptyState(
                icon = Icons.Outlined.Gavel,
                title = if (viewModel.showingOpen) "No appeals waiting" else "No closed appeals",
                subtitle = if (viewModel.showingOpen) "Nobody is asking to be reinstated." else null,
            )
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(viewModel.items, key = { it.id }) { appeal ->
                AppealRow(
                    appeal = appeal,
                    open = viewModel.showingOpen,
                    onResolve = { viewModel.resolve(appeal.id) },
                    onReinstate = { viewModel.reinstate(appeal.userId) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun AppealRow(
    appeal: AppealItem,
    open: Boolean,
    onResolve: () -> Unit,
    onReinstate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QueueByline(appeal.user, appeal.createdAt)
        // Whether the suspension is still in force. An appeal can outlive the
        // suspension it is about — somebody else may have lifted it — and a
        // moderator about to "let them back in" needs to know they are already in.
        Text(
            text = if (appeal.stillSuspended) "Still suspended" else "Not currently suspended",
            style = MaterialTheme.typography.labelMedium,
            color = if (appeal.stillSuspended) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(text = appeal.message, style = MaterialTheme.typography.bodyMedium)
        // Both halves of what is being appealed, in one place: the sentence the
        // moderator wrote, and the incident it answered. Only while it is still
        // in force — once lifted, this is history rather than the decision.
        if (appeal.stillSuspended) {
            Text(
                text = "Suspended for: " +
                    appeal.suspensionReason.orEmpty().ifBlank { "no reason recorded" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SuspensionCitationCard(appeal.cited, emptyLabel = "No report was cited.")
        }
        if (open) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (appeal.stillSuspended) {
                    TextButton(onClick = onReinstate) { Text("Let them back in") }
                }
                TextButton(onClick = onResolve) { Text("Close without lifting") }
            }
        }
    }
}
