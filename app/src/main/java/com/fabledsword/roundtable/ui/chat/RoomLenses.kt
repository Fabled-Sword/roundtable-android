package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.ui.common.PollManage
import com.fabledsword.roundtable.ui.common.PollResults
import com.fabledsword.roundtable.ui.common.rememberNow
import com.fabledsword.roundtable.util.flattenLinkCards
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.util.stripInlineText
import kotlinx.datetime.Instant

// The lenses over a room's messages, rendered: the pinned rail, a message's
// poll, and a message's gathered replies. Each is another way of reading the
// SAME timeline — nothing here is a second copy of a conversation. Split out of
// ChatRoomScreen.kt when that file crossed detekt's per-file function ceiling,
// along a seam that was already there.


/** A message's replies, gathered under what they answer.
 *
 *  A LENS, not a container: every row here is still sitting in the timeline
 *  where it was said, and tapping one goes there. That is why these rows carry
 *  no actions of their own — one message with two sets of buttons is two copies
 *  that can disagree about their own reactions.
 *
 *  One level deep. A reply to a reply is a first-class message in the timeline,
 *  so nothing is hidden by not recursing — and a chat stream that also nests is
 *  unreadable on a phone.
 */
@Composable
internal fun MessageThread(
    message: ChatMessage,
    lenses: RoomLensesViewModel,
    thread: ThreadNav,
) {
    if (message.replyCount <= 0) return
    val open = message.id in lenses.state.openThreads
    val label = if (message.replyCount == 1) "1 reply" else "${message.replyCount} replies"
    TextButton(onClick = { lenses.toggleThread(message.id) }) {
        Text(
            text = if (open) "Hide $label" else label,
            style = MaterialTheme.typography.labelMedium,
        )
    }
    if (!open) return
    when {
        message.id in lenses.state.loadingThreads -> Text(
            text = "Loading replies…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Asked for, and nothing came back: the count and the list agree because
        // both exclude deleted replies, so this is the honest explanation rather
        // than a blank space under a count that promised something.
        lenses.state.replies[message.id].orEmpty().isEmpty() -> Text(
            text = "Those replies have since been deleted.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> ThreadRows(lenses.state.replies.getValue(message.id), thread)
    }
}

@Composable
private fun ThreadRows(replies: List<ChatMessage>, thread: ThreadNav) {
    Column(
        modifier = Modifier.padding(start = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        replies.forEach { reply ->
            // Every row taps now: the jump fetches what it needs rather than
            // being limited to whatever page happens to be loaded.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { thread.onJump(reply.id) },
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = threadRowHeader(reply, rememberNow()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = htmlToPlainText(flattenLinkCards(stripInlineText(reply.bodyHtml))),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun threadRowHeader(reply: ChatMessage, now: Instant): String {
    val who = reply.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown"
    val said = relativeTime(reply.createdAt, now)
    // A reply that itself drew replies: say so, but don't nest. The deeper one
    // is a first-class message in the timeline.
    val deeper = when {
        reply.replyCount == 1 -> " · 1 reply"
        reply.replyCount > 1 -> " · ${reply.replyCount} replies"
        else -> ""
    }
    return "$who · $said$deeper"
}

/** A poll asked in this message.
 *
 *  It folds itself away once you've answered — the ask is what needed to be
 *  unmissable, not your own answer — but a CLOSED poll stays open, because the
 *  result is the point of having asked. The fold is re-openable without
 *  retracting the vote.
 *
 *  On the viewer's own poll it also offers closing it and, once a scheduling
 *  poll is closed, putting its date on the calendar.
 */
@Composable
internal fun MessagePoll(message: ChatMessage, lenses: RoomLensesViewModel, onOpenEvent: (eventId: String) -> Unit) {
    val poll = lenses.pollFor(message) ?: return
    var promoting by remember(message.id) { mutableStateOf(false) }
    if (lenses.isPollFolded(message)) {
        val votes = if (poll.totalVoters == 1) "1 vote" else "${poll.totalVoters} votes"
        TextButton(onClick = { lenses.expandPoll(message.id) }) {
            Text("You answered · $votes so far", style = MaterialTheme.typography.labelMedium)
        }
        return
    }
    val own = lenses.selfId != null && message.author?.id == lenses.selfId
    PollResults(
        poll = poll,
        onVote = { ids -> lenses.act(message, poll.id, PollAction.Vote(ids)) },
        manage = if (own) {
            PollManage(
                onClose = { lenses.act(message, poll.id, PollAction.Close) },
                onAddToCalendar = { promoting = true },
            )
        } else {
            null
        },
        onOpenEvent = onOpenEvent,
    )
    if (promoting) {
        PollToEventDialog(poll, pollTitleSeed(message), onDismiss = { promoting = false }) { request, onDone ->
            lenses.act(message, poll.id, PollAction.Promote(request)) { ok ->
                onDone(ok)
                if (ok) promoting = false
            }
        }
    }
}

/** The event title a poll suggests: its question's first line, without the
 *  question mark ("When should we do game night?" → "When should we do game
 *  night"), since the question is usually most of the answer. */
private fun pollTitleSeed(message: ChatMessage): String =
    htmlToPlainText(message.bodyHtml).lineSequence().firstOrNull().orEmpty().trim().trimEnd('?')

/** Pinned messages, above the timeline.
 *
 *  Mostly polls now — asking pins the message so the question doesn't scroll out
 *  of a busy channel in minutes, and the pin lapses on its own once the answer
 *  has been up a while. A pinned poll shows its options here, not just its
 *  question: a pin you can't answer from defeats the pin.
 *
 *  Renders nothing when there is nothing pinned, so it costs a quiet room no
 *  space at all.
 */
@Composable
internal fun PinnedRail(lenses: RoomLensesViewModel, onOpenEvent: (eventId: String) -> Unit) {
    val pinned = lenses.state.pinned
    if (pinned.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "📌 PINNED",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        pinned.forEach { message ->
            Text(
                text = "${message.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown"}: " +
                    htmlToPlainText(flattenLinkCards(stripInlineText(message.bodyHtml))),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            MessagePoll(message, lenses, onOpenEvent)
        }
    }
}
