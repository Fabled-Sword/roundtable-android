package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.chat.dividerLabel
import com.fabledsword.roundtable.feed.isGoldStar
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.ui.common.EmojiPickerSheet
import com.fabledsword.roundtable.ui.feed.QuickEmojiPicker
import com.fabledsword.roundtable.ui.feed.StarSlot
import com.fabledsword.roundtable.util.clockTime
import com.fabledsword.roundtable.util.hasPicture
import com.fabledsword.roundtable.util.picturesCovered

/**
 * Everything you can do to a message, in one sheet from the bottom.
 *
 * **This is a deliberate divergence from the web client**.
 * On the web a message row has room beside it for a ＋ and a ⋮; on
 * a phone a ＋ under every message would spend vertical space on an
 * affordance most messages never use, on every row, so that a reaction could
 * be one tap instead of two.
 *
 * So the ＋ leaves the row entirely and the reactions live here, above the
 * message's actions. It is the shape people already know
 * from Discord, and on a phone it puts everything within a thumb's reach of the
 * bottom of the screen rather than at the top of a long message.
 *
 * Reaction CHIPS stay in the row. They are content — what people said about the
 * message — not a control, and hiding them behind a tap would be hiding the
 * conversation.
 */
/**
 * The two sheets a message can open, and the one state that decides which.
 *
 * They are siblings rather than nested: a `ModalBottomSheet` opened from inside
 * another one leaves two scrims and two drag handles over the same content, and
 * dismissing the top one drops the reader back into a sheet they had already
 * finished with. Reaching for the greyed face CLOSES the actions and opens the
 * picker in its place.
 */
@Composable
internal fun MessageSheets(
    message: ChatMessage,
    isOwn: Boolean,
    canModerate: Boolean,
    actions: MessageActions,
    onDismiss: () -> Unit,
) {
    var searching by remember { mutableStateOf(false) }
    if (searching) {
        EmojiPickerSheet(
            onPick = { token ->
                searching = false
                onDismiss()
                actions.onReact(message, token)
            },
            // Dismissing the picker ends the whole interaction rather than
            // returning to the actions: the reader went looking for an emoji and
            // decided against one, which is not a request to see Reply and Pin.
            onDismiss = {
                searching = false
                onDismiss()
            },
        )
        return
    }
    MessageActionsSheet(
        message = message,
        isOwn = isOwn,
        canModerate = canModerate,
        actions = actions,
        onDismiss = onDismiss,
        onSearchEmoji = { searching = true },
    )
}

/**
 * When this message was said, at the head of its sheet.
 *
 * The transcript does not put a clock time on every row: the gutter is an
 * avatar wide and a localized short time does not fit in it ("9:25 P").
 * Widening the gutter would indent every message in the app to make room for
 * the least important thing on the row, so the time is in the byline, said
 * once per run.
 *
 * The web hides the per-message time behind hover. A phone has no hover, and
 * long-pressing is the touch equivalent of asking, so the answer lives here.
 *
 * It doubles as a header — the sheet never said which message it was about.
 */
@Composable
private fun MessageWhen(message: ChatMessage) {
    Text(
        text = "${dividerLabel(message.createdAt)} at ${clockTime(message.createdAt)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
}

/** The gold-star slot for this message's quick row: none on your own words — a
 *  star there would mean nothing — and marked given when you already starred it. */
private fun starSlotFor(message: ChatMessage, isOwn: Boolean): StarSlot? =
    if (isOwn) null else StarSlot(given = message.reactions.any { isGoldStar(it.emoji) && it.you })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
private fun MessageActionsSheet(
    message: ChatMessage,
    isOwn: Boolean,
    canModerate: Boolean,
    actions: MessageActions,
    onDismiss: () -> Unit,
    onSearchEmoji: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            MessageWhen(message)
            // Reactions first: the most common thing anybody does to a message,
            // and the reason the sheet is worth opening at all.
            QuickEmojiPicker(
                onPick = { emoji ->
                    onDismiss()
                    actions.onReact(message, emoji)
                },
                onMore = onSearchEmoji,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                star = starSlotFor(message, isOwn),
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            MessageSheetAction("Reply") {
                onDismiss()
                actions.onReply(message)
            }
            // Forwarding and promoting are things done to a channel's messages.
            // A reply on a post is already in the stream, on its post.
            if (message.threadPostId == null) ChannelActions(message, actions, onDismiss)
            if (isOwn) {
                MessageSheetAction("Edit") {
                    onDismiss()
                    actions.onEdit(message)
                }
                // Only where there is a picture to cover. `spoiler` is an
                // attribute on the image node rather than an inline mark, so
                // nothing the composer can type reaches it — on the web the same
                // button covers a selected picture or a text selection, and a
                // phone has no selectable picture to point at.
                // Not on a post's reply: its composer here is text only, and the
                // web client covers pictures there.
                if (hasPicture(message.bodyJson) && message.threadPostId == null) {
                    val covered = picturesCovered(message.bodyJson)
                    MessageSheetAction(if (covered) "Uncover picture" else "Cover picture") {
                        onDismiss()
                        actions.onToggleCover(message)
                    }
                }
                MessageSheetAction("Delete") {
                    onDismiss()
                    actions.onDelete(message)
                }
            }
            if (canModerate && message.threadPostId == null) {
                MessageSheetAction(if (message.pinned) "Unpin" else "Pin") {
                    onDismiss()
                    actions.onTogglePin(message)
                }
            }
        }
    }
}

@Composable
private fun ChannelActions(message: ChatMessage, actions: MessageActions, onDismiss: () -> Unit) {
    // Relaying somebody's words into another conversation. Offered on any
    // message, not just your own — forwarding is quoting, and what you
    // quote is usually what somebody else said.
    MessageSheetAction("Forward…") {
        onDismiss()
        actions.onForward(message)
    }
    // Hands over only the message id. The server suggests the conversation
    // around it, and the promoter picks the messages from there.
    MessageSheetAction("Promote to the stream") {
        onDismiss()
        actions.onPromote(message)
    }
}

/** A full-width row, because a sheet is reached with a thumb and a menu-sized
 *  tap target on a phone is a mis-tap waiting to happen. Shared with the person
 *  sheet: two sheets from the same transcript should feel like one thing. */
@Composable
internal fun MessageSheetAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}
