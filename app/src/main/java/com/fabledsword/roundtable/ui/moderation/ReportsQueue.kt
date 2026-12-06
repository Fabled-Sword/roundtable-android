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
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import com.fabledsword.roundtable.models.wire.ReportItem
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.EmojiText
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.htmlToAnnotatedString

/**
 * Reported content, and the two things a moderator can do about it.
 *
 * Resolve and Dismiss are both "I have dealt with this" — the difference is
 * whether the report was RIGHT. Keeping them apart is what makes the settled
 * list worth reading later, and it is the distinction the server stores.
 */
@Composable
internal fun ReportsQueue(viewModel: ReportsViewModel = hiltViewModel()) {
    if (!viewModel.allowed) {
        QueueForbidden("reported content")
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        QueueScope(viewModel.showingOpen, settledLabel = "Handled", onSelect = viewModel::showOpen)
        viewModel.error?.let { QueueError(it, onDismiss = viewModel::dismissError) }
        if (viewModel.items.isEmpty() && !viewModel.loading) {
            EmptyState(
                icon = Icons.Outlined.Flag,
                title = if (viewModel.showingOpen) "Nothing reported" else "Nothing handled yet",
                subtitle = if (viewModel.showingOpen) {
                    "Reports members file will land here."
                } else {
                    null
                },
            )
            return@Column
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(viewModel.items, key = { it.id }) { report ->
                ReportRow(
                    report = report,
                    open = viewModel.showingOpen,
                    onDecide = viewModel::decide,
                    // Only when this moderator holds `moderate_users` AND the
                    // author is somebody other than them — the server refuses
                    // both of those, and a control that only refuses is noise.
                    onSuspend = report.suspendableAuthorId(viewModel.canSuspend, viewModel.selfId)
                        ?.let { authorId ->
                            { reason: String, days: Int? ->
                                viewModel.suspendAuthor(report.id, authorId, reason, days)
                            }
                        },
                )
                HorizontalDivider()
            }
        }
    }
}

/** The author this report is against, when suspending them is actually on the
 *  table. Null covers every reason it is not: no capability, no resolved
 *  target, or the moderator reading their own report. */
private fun ReportItem.suspendableAuthorId(canSuspend: Boolean, selfId: String?): String? {
    if (!canSuspend) return null
    return target?.author?.id?.takeIf { it != selfId }
}

@Composable
private fun ReportRow(
    report: ReportItem,
    open: Boolean,
    onDecide: (String, String) -> Unit,
    onSuspend: ((String, Int?) -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        QueueByline(report.reporter, report.createdAt, prefix = "Reported by")
        Text(
            text = report.category.replace('_', ' ').replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        // The rule they cited, when they cited one. It is the moderator's
        // shortcut to "is this actually against anything".
        report.rule?.let { rule ->
            Text(
                text = "Cited: ${rule.title}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        report.note?.takeIf { it.isNotBlank() }?.let { note ->
            Text(text = note, style = MaterialTheme.typography.bodyMedium)
        }
        ReportedContent(report)
        if (open) {
            ReportActions(report, onDecide, onSuspend)
        }
    }
}

/**
 * The three things a moderator can do about an open report.
 *
 * Suspending sits with the other two rather than on the author's profile, and
 * that placement IS the feature: a suspension raised from here cites what it
 * answered without anybody retyping it, which is what makes the cited path the
 * path of least resistance rather than the diligent one.
 */
@Composable
private fun ReportActions(
    report: ReportItem,
    onDecide: (String, String) -> Unit,
    onSuspend: ((String, Int?) -> Unit)?,
) {
    var asking by remember { mutableStateOf(false) }
    val authorName = report.target?.author?.displayName?.takeIf { it.isNotBlank() } ?: "this member"
    if (asking && onSuspend != null) {
        SuspendDialog(
            displayName = authorName,
            citesReport = true,
            onConfirm = { reason, days ->
                asking = false
                onSuspend(reason, days)
            },
            onDismiss = { asking = false },
        )
    }
    // The two triage verdicts side by side; suspending on its own line beneath.
    // Partly because three labels do not fit a narrow phone, and partly because
    // they are not three peers — the third one acts on a person.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { onDecide(report.id, ReportItem.STATUS_RESOLVED) }) {
            Text("Acted on it")
        }
        TextButton(onClick = { onDecide(report.id, ReportItem.STATUS_DISMISSED) }) {
            Text("No action")
        }
    }
    if (onSuspend != null) {
        TextButton(onClick = { asking = true }) {
            Text("Suspend author…", color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * What was reported, quoted.
 *
 * A moderator cannot decide without seeing it, and making them navigate to the
 * message first is how a queue stops getting worked. Gone entirely when the
 * server could not resolve the target — hard-deleted since the report was filed.
 */
@Composable
private fun ReportedContent(report: ReportItem) {
    val target = report.target ?: return
    val linkColor = MaterialTheme.colorScheme.primary
    Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            QueueByline(target.author, report.createdAt)
            if (target.removed) {
                Text(
                    text = "Already removed",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            EmojiText(
                text = htmlToAnnotatedString(target.bodyHtml, linkColor),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = QUOTE_LINES,
            )
        }
    }
}

/** Enough to judge by, short enough that one long message doesn't hide the
 *  next report. Opening the message itself is still the way to read it all. */
private const val QUOTE_LINES = 8
