package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.PromotionBlock
import com.fabledsword.roundtable.ui.common.PollResults
import com.fabledsword.roundtable.ui.common.QuotedMessage
import com.fabledsword.roundtable.util.flattenLinkCards
import com.fabledsword.roundtable.util.htmlToAnnotatedString

/** The transcript half of a stream card: the messages the post promoted, then
 *  its newest replies.
 *
 *  A post's own body is only its title; the substance is the messages chosen
 *  from the source room when it was promoted. They are read from the room, so
 *  an edit or a deletion there shows up here.
 */
@Composable
internal fun PromotionSection(
    promotion: PromotionBlock,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onFilterRoom: (roomId: String, label: String) -> Unit,
    onOpenEvent: ((eventId: String) -> Unit)? = null,
) {
    // Straight on the card, not in a panel of its own. The card was a box
    // holding a box holding a reply's quote — three frames deep for one
    // conversation. The card already says "this is one
    // thing"; a reply's quote is the only frame left inside it.
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Provenance as a chip you can act on: tapping it shows only what came
        // from this channel. Open is the second step, and only for members.
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChipText(
                text = promotion.roomLabel,
                selected = false,
                onClick = { onFilterRoom(promotion.roomId, promotion.roomLabel) },
            )
            if (promotion.canOpen) {
                Text(
                    text = "Open →",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        onOpenRoom(promotion.roomId, promotion.roomLabel)
                    },
                )
            }
        }
        PromotionMeta(promotion)
        promotion.preview.forEach { message ->
            PromotionLine(message)
            // A poll asked inside the promoted stretch IS the substance of that
            // stretch — without its options the card shows a question and
            // nothing else. Read-only: voting is scoped to room membership, and
            // the stream reaches further than the room does. A poll that became
            // an event links to it, the outcome the stretch led to.
            message.poll?.let { poll -> PollResults(poll = poll, votable = false, onOpenEvent = onOpenEvent) }
        }
        NewestReplies(promotion)
    }
}

/** The last few replies on the post, under a count. Tapping the card opens the
 *  post, where all of them are and where you reply. */
@Composable
private fun NewestReplies(promotion: PromotionBlock) {
    if (promotion.replies.isEmpty()) return
    val count = maxOf(promotion.replyCount, promotion.replies.size)
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Text(
        text = when {
            count == 1 -> "1 reply"
            count > promotion.replies.size -> "Latest of $count replies"
            else -> "$count replies"
        },
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    promotion.replies.forEach { PromotionLine(it) }
}

@Composable
private fun PromotionMeta(promotion: PromotionBlock) {
    val people = if (promotion.participants == 1) "1 person" else "${promotion.participants} people"
    val messages =
        if (promotion.messageCount == 1) "1 message" else "${promotion.messageCount} messages"
    // The room label is NOT repeated here: the chip above is where provenance
    // lives.
    Text(
        text = "$people · $messages",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** One line of the transcript — and, when it answers something, what it answers.
 *
 *  Replies are most of what a promoted stretch collects, so rendering them flat
 *  turns an exchange into a list of unrelated remarks. Quoted with the same
 *  treatment the room itself uses, so the two surfaces agree about the shape of
 *  the conversation they are both showing. */
@Composable
private fun PromotionLine(message: ChatMessage) {
    val linkColor = MaterialTheme.colorScheme.primary
    // Capped at three lines below, so a card is flattened to its title rather
    // than drawn: an excerpt is a glimpse of the room, not the room.
    val body = htmlToAnnotatedString(flattenLinkCards(message.bodyHtml), linkColor)
    // The name over the words, as the room shows them, rather than run into
    // the start of the line, where it read as part of the sentence.
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        message.replyTo?.let { QuotedMessage(it) }
        Text(
            text = message.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
