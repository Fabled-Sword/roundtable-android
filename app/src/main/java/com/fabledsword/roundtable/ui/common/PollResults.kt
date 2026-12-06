package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.feed.nextPollSelection
import com.fabledsword.roundtable.feed.pollOptionLabel
import com.fabledsword.roundtable.models.wire.PollOptionSummary
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.ui.theme.glassCardColors

/** A poll's options with their tallies.
 *
 *  Lives in common because a poll is asked in a channel but can be read from
 *  two places: the message that asked it, and a promoted card's transcript.
 *
 *  [votable] is false when the viewer can see the poll but may not answer it —
 *  reading a promotion of a room you aren't in. Voting is scoped to room
 *  membership, so offering a tap that would 403 is worse than showing the
 *  result plainly.
 *
 *  The person who asked gets [manage]: closing the poll early, and, once a
 *  scheduling poll is closed, putting its date on the calendar. A poll that
 *  already made an event links to it for everyone through [onOpenEvent].
 */
@Composable
fun PollResults(
    poll: PollSummary,
    votable: Boolean = true,
    onVote: (List<String>) -> Unit = {},
    manage: PollManage? = null,
    onOpenEvent: ((eventId: String) -> Unit)? = null,
) {
    val open = votable && !poll.isClosed
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            poll.options.forEach { option ->
                PollOptionRow(
                    option = option,
                    totalVoters = poll.totalVoters,
                    enabled = open,
                    onClick = { onVote(nextPollSelection(poll, option.id)) },
                )
            }
            PollFooter(poll, manage, onOpenEvent)
        }
    }
}

/** What the asker of a poll can do with it. */
class PollManage(
    val onClose: () -> Unit,
    val onAddToCalendar: () -> Unit,
)

/** The vote count, then the poll's outcome or the asker's next step: a link to
 *  the event it became; "Add to calendar" once a scheduling poll is closed
 *  (never while it is open, since that would freeze a result people are still
 *  changing); "Close poll" while it is open. */
@Composable
private fun PollFooter(poll: PollSummary, manage: PollManage?, onOpenEvent: ((String) -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pollSummaryLine(poll),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val eventId = poll.eventId
        when {
            eventId != null && onOpenEvent != null -> TextButton(onClick = { onOpenEvent(eventId) }) {
                Icon(Icons.Outlined.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("On the calendar", modifier = Modifier.padding(start = 4.dp))
            }
            manage == null -> Unit
            !poll.isClosed -> TextButton(onClick = manage.onClose) { Text("Close poll") }
            poll.isScheduling && eventId == null -> TextButton(onClick = manage.onAddToCalendar) {
                Icon(Icons.Outlined.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Add to calendar", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

@Composable
private fun PollOptionRow(
    option: PollOptionSummary,
    totalVoters: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val fraction = option.votes.toFloat() / totalVoters.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val label = pollOptionLabel(option)
            Text(
                text = if (option.voted) "✓ $label" else label,
                style = MaterialTheme.typography.bodySmall,
                color = if (option.voted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = option.votes.toString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // A candidate date's note, under its date.
        if (option.startsAt != null && option.text.isNotBlank()) {
            Text(
                text = option.text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
    }
}

private fun pollSummaryLine(poll: PollSummary): String {
    val voters = if (poll.totalVoters == 1) "1 vote" else "${poll.totalVoters} votes"
    return if (poll.isClosed) "$voters · closed" else voters
}
