package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.ui.common.EmojiText
import com.fabledsword.roundtable.ui.common.LinkCardRow
import com.fabledsword.roundtable.ui.common.QuotedMessage
import com.fabledsword.roundtable.util.forwardedCards
import com.fabledsword.roundtable.util.hasSpoiler
import com.fabledsword.roundtable.util.htmlToAnnotatedString
import com.fabledsword.roundtable.util.linkCards
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.stripAttachments
import com.fabledsword.roundtable.util.stripForwards
import com.fabledsword.roundtable.util.stripInlineText
import com.fabledsword.roundtable.util.stripLinkCards

/**
 * One message as a transcript draws it: face, name, body, reactions, and the
 * long-press sheet. The channel's rows and a post's replies are both drawn by
 * this, so the two never disagree about what a message looks like.
 *
 * [lenses] and [thread] belong to a channel: a poll it pinned, and the replies
 * it gathers. A post's reply has neither, and passes null.
 */
// combinedClickable is still experimental in foundation; the long press is what
// needs it.
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MessageRow(
    message: ChatMessage,
    baseUrl: String?,
    isOwn: Boolean,
    canModerate: Boolean,
    actions: MessageActions,
    lenses: RoomLensesViewModel?,
    thread: ThreadNav?,
    delivery: Delivery = Delivery.SENT,
    localImage: String? = null,
    pendingFile: String? = null,
    // This message continues the run above it — same person, moments later. The
    // decision is MessageList's (see chat/MessageGroups.kt); the row only obeys
    // it, by dropping its header and holding the body's column.
    grouped: Boolean = false,
    // This message is new enough for its animations to start themselves. Also
    // the list's decision (see chat/AutoplayWindow.kt) and for the same reason:
    // it depends on where this row sits among the others, which a row cannot
    // see. Passed straight through to the body.
    autoplay: Boolean = false,
) {
    // Someone this viewer blocked. A row rather than a gap, so the replies
    // around it still read as a conversation — and a row with no name, no
    // picture and no words, because "Blocked message" over their face would
    // deliver the person several times a screen. No actions either: there is
    // nothing here to reply to, react to or report.
    if (message.blocked) {
        BlockedMessageRow()
        return
    }
    // A long press anywhere on the message is now the ONLY way in. The ⋮ that
    // used to sit at the end of every row went with this change.
    // It was there for
    // discoverability, and that was a real argument — but it was a permanent
    // control on every row for a menu most messages never open, and a long
    // press is the gesture people already arrive with. It is also the only one
    // that works when a message fills the screen and the end of the row has
    // scrolled off, which was already true before this.
    var actionsOpen by remember(message.id) { mutableStateOf(false) }
    if (actionsOpen && !message.removed) {
        MessageSheets(
            message = message,
            isOwn = isOwn,
            canModerate = canModerate,
            actions = actions,
            onDismiss = { actionsOpen = false },
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                // No onClick behaviour: tapping a message should still do
                // nothing, and giving it one here would swallow taps meant for
                // a link or a reaction chip inside the row.
                onClick = {},
                onLongClick = { if (!message.removed) actionsOpen = true },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // The gutter holds its width whether or not it holds a face, so a run
        // keeps one straight left edge instead of stepping in and out.
        //
        // Grouped, it holds NOTHING. It carried the clock time for two days and
        // the time never fitted: the gutter is an avatar wide (40dp) and a
        // localized short time needs about 56dp, so it clipped to "9:25 P".
        // Widening it would indent every message in the app to make room for
        // the least important thing on the row, so the time went back to the
        // byline, where there is space for it and where it is only said once
        // per run.
        //
        // The web hides it behind hover. A phone has no hover, so the equivalent
        // here is the long-press sheet, which now opens with the full date and
        // time — see MessageActionsSheet. "Ask and be told" either way.
        if (grouped) {
            Spacer(modifier = Modifier.width(AVATAR_SIZE))
        } else {
            // Nothing to open for an unknown sender, so the face stays inert
            // rather than opening a sheet about nobody.
            val author = message.author
            MessageAvatar(
                url = mediaUrl(baseUrl, author?.avatarPath),
                initial = author?.displayName?.firstOrNull(),
                onClick = if (author == null) null else ({ actions.onOpenPerson(message) }),
                clickLabel = author?.displayName?.let { "Actions for $it" },
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!grouped) MessageByline(message, delivery)
            MessageContent(message, baseUrl, actions, lenses, thread, localImage, pendingFile, autoplay)
        }
    }
}

/**
 * The words, tabbed in under the name.
 *
 * The name is the parent and the messages are its children — the same nesting
 * the channel rail uses for a space and its channels. The indent holds for a
 * GROUPED row too, which is the point: a run stays one column under one name.
 */
@Composable
@Suppress("LongParameterList")
private fun MessageContent(
    message: ChatMessage,
    baseUrl: String?,
    actions: MessageActions,
    lenses: RoomLensesViewModel?,
    thread: ThreadNav?,
    localImage: String?,
    pendingFile: String?,
    autoplay: Boolean = false,
) {
    Column(
        modifier = Modifier.padding(start = BODY_INDENT),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        message.replyTo?.let { reply ->
            QuotedMessage(reply, onJump = thread?.let { { it.onJump(reply.id) } })
        }
        MessageBody(message, baseUrl, actions.onOpenMessage, localImage, pendingFile, autoplay)
        if (!message.removed) {
            lenses?.let { MessagePoll(message, it, actions.onOpenEvent) }
            MessageReactions(message.id, message.reactions, onReact = { actions.onReact(message, it) })
            if (lenses != null && thread != null) MessageThread(message, lenses, thread)
            PromotedChips(message.promotedIn, actions.onOpenPost)
        }
    }
}

@Composable
private fun MessageBody(
    message: ChatMessage,
    baseUrl: String?,
    onOpenMessage: (roomId: String, messageId: String) -> Unit,
    localImage: String? = null,
    pendingFile: String? = null,
    autoplay: Boolean = false,
) {
    if (message.removed) {
        RemovedMessage(message)
        return
    }
    val linkColor = MaterialTheme.colorScheme.primary
    // Covered content stays covered until this reader asks. Per message rather
    // than per run: the web client reveals one element at a time, which a
    // cascade makes free and which here would mean tracking a position inside a
    // flattened string. Asking once per message is the honest version of that.
    var revealed by remember(message.id) { mutableStateOf(false) }
    // A body has no separate media array, so an inline <img> IS the image. Pull the
    // sources out and render them; flattening the tag to text would drop it.
    // Forwards come out with the attachments and for the same reason: flattened
    // into the text, somebody else's words would run into the sender's own with
    // nothing to say the quotation is a quotation.
    val forwards = remember(message.bodyHtml) { forwardedCards(message.bodyHtml) }
    // And link previews with them, for the third time and the same reason: the
    // class names the card's structure lives in mean nothing to HtmlCompat, so
    // flattened it became one run-on line of link text.
    val cards = remember(message.bodyHtml) { linkCards(message.bodyHtml) }
    val body = remember(message.bodyHtml, linkColor, revealed) {
        htmlToAnnotatedString(
            stripLinkCards(stripForwards(stripAttachments(stripInlineText(message.bodyHtml)))),
            linkColor,
            revealSpoilers = revealed,
        )
    }
    // bodyLarge: the words are what a transcript is for, so they are the largest
    // text in it. Names, times and marks sit a step below them.
    if (body.isNotBlank()) {
        EmojiText(text = body, style = MaterialTheme.typography.bodyLarge)
    }
    forwards.forEach { card ->
        ForwardedCardRow(card) { onOpenMessage(card.roomId, card.messageId) }
    }
    cards.forEach { card -> LinkCardRow(card, baseUrl) }
    if (!revealed && hasSpoiler(message.bodyHtml)) {
        Text(
            text = "Show hidden content",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { revealed = true },
        )
    }
    MessageMedia(message.bodyHtml, baseUrl, localImage, pendingFile, revealed, autoplay)
}

/**
 * A message that was taken down.
 *
 * Everyone gets the tombstone — a silent hole would read as "nothing was ever
 * here", which is false. The BODY only rides the wire to the author and to
 * moderators, who may need to see what a restore would bring back, so a
 * non-empty body IS the permission: the server has already decided, and the
 * client does not re-litigate it or hide what it was sent.
 *
 * Collapsed by default even for them. Being able to check is the point; not
 * carrying on reading a thing that is supposed to be gone.
 */
@Composable
private fun RemovedMessage(message: ChatMessage) {
    var expanded by remember(message.id) { mutableStateOf(false) }
    val canReview = message.bodyHtml.isNotBlank()
    val linkColor = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Message deleted",
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canReview) {
                Text(
                    text = if (expanded) "Hide content" else "Show content",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
        }
        if (canReview && expanded) {
            EmojiText(
                text = htmlToAnnotatedString(stripInlineText(message.bodyHtml), linkColor),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
