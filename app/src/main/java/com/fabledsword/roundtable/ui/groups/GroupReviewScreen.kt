package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.PendingGroup
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.TextInputDialog
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow
import kotlinx.datetime.Instant

/**
 * The review queue for member-proposed spaces.
 *
 * Each proposal renders **beside the groups it resembles**, because the question
 * being answered is "does this already exist" rather than "is this person
 * worthy". A queue that made you go looking for that answer would get
 * rubber-stamped, which is the failure this whole feature exists to avoid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupReviewScreen(
    onBack: () -> Unit,
    viewModel: GroupReviewViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Proposed groups") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            val error = state.error
            when {
                state.loading && state.pending.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
                error != null && state.pending.isEmpty() -> QueueError(error, viewModel::load)
                state.pending.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.TaskAlt,
                    title = "Nothing waiting",
                    subtitle = "Groups members propose will appear here for review.",
                )
                else -> QueueList(state, viewModel)
            }
        }
    }
    state.rejecting?.let { group ->
        TextInputDialog(
            title = "Not approving “${group.name}”",
            label = "Reason",
            initial = "",
            confirmLabel = "Reject",
            // Required, not optional: this is shown to the person who proposed
            // it, and a rejection without a reason reads as contempt for the
            // effort they put in.
            onConfirm = { viewModel.confirmReject(group, it) },
            onDismiss = viewModel::cancelReject,
        )
    }
}

@Composable
private fun QueueList(state: GroupReviewUiState, viewModel: GroupReviewViewModel) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(state.pending, key = { it.id }) { group ->
            ProposalCard(
                group = group,
                deciding = group.id in state.deciding,
                onApprove = { viewModel.approve(group) },
                onReject = { viewModel.startReject(group) },
            )
        }
    }
}

@Composable
private fun ProposalCard(
    group: PendingGroup,
    deciding: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = proposedBy(group, rememberNow()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The description IS the thing being evaluated — it's what a member
            // reads to decide whether to join, and what a reviewer compares
            // against what already exists.
            group.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (group.similar.isNotEmpty()) {
                SimilarList(group)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(shape = ButtonShape, onClick = onApprove, enabled = !deciding) { Text("Approve") }
                OutlinedButton(shape = ButtonShape, onClick = onReject, enabled = !deciding) { Text("Reject") }
            }
        }
    }
}

/** What this proposal resembles — the comparison the decision is actually made
 *  against, so it sits with the proposal rather than a search away. */
@Composable
private fun SimilarList(group: PendingGroup) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Already exists?",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        group.similar.forEach { other ->
            Text(
                text = "• ${other.name}${other.description?.let { " — $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun proposedBy(group: PendingGroup, now: Instant): String {
    val who = group.createdBy?.displayName?.takeIf { it.isNotBlank() } ?: "Someone"
    val age = relativeTime(group.createdAt, now).takeIf { it.isNotEmpty() }
    return listOfNotNull("Proposed by $who", age).joinToString(" · ")
}

@Composable
private fun QueueError(message: String, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(24.dp),
    ) {
        Text(text = message, style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}
