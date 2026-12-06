package com.fabledsword.roundtable.ui.postdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.chat.applyMention
import com.fabledsword.roundtable.chat.mentionQuery
import com.fabledsword.roundtable.models.wire.PromotionBlock
import com.fabledsword.roundtable.ui.chat.Composer
import com.fabledsword.roundtable.ui.chat.ComposerBanner
import com.fabledsword.roundtable.ui.chat.ComposerMode
import com.fabledsword.roundtable.ui.chat.MentionPicker
import com.fabledsword.roundtable.ui.chat.MessageActions
import com.fabledsword.roundtable.ui.chat.MessageRow
import com.fabledsword.roundtable.ui.chat.rememberDraftField

/**
 * The replies under a post, oldest first, as rows of the transcript. They are
 * drawn by the channel's own message row, so a reply reads and behaves like
 * any message: long-press to react, reply, edit or delete.
 */
internal fun LazyListScope.postReplies(
    promotion: PromotionBlock,
    viewModel: PostRepliesViewModel,
    baseUrl: String?,
    actions: MessageActions,
) {
    val state = viewModel.state
    val count = state.replyCount ?: promotion.replyCount
    item(key = "replies-heading") {
        Text(
            text = if (count == 1) "1 reply" else "$count replies",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when {
        state.loading && state.replies.isEmpty() -> item(key = "replies-loading") { RepliesNote("Loading replies…") }
        state.error != null && state.replies.isEmpty() -> item(key = "replies-error") {
            Column {
                RepliesNote(state.error)
                TextButton(onClick = viewModel::load) { Text("Try again") }
            }
        }
        state.replies.isEmpty() -> item(key = "replies-empty") {
            RepliesNote(if (promotion.canReply) "No replies yet. Say something below." else "No replies yet.")
        }
        else -> items(state.replies, key = { it.id }) { message ->
            MessageRow(
                message = message,
                baseUrl = baseUrl,
                isOwn = message.author?.id == viewModel.selfId,
                canModerate = false,
                actions = actions,
                lenses = null,
                thread = null,
            )
        }
    }
    if (state.cursor != null) {
        item(key = "replies-more") {
            TextButton(onClick = viewModel::loadMore, enabled = !state.loadingMore) {
                Text(if (state.loadingMore) "Loading…" else "Show more replies")
            }
        }
    }
}

@Composable
private fun RepliesNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** What a long-press on a reply can do. Forwarding, promoting and pinning are
 *  for a channel's messages, and the sheet leaves them off a reply. */
@Composable
internal fun rememberReplyActions(
    viewModel: PostRepliesViewModel,
    onOpenUser: (handle: String) -> Unit,
): MessageActions {
    val openUser by rememberUpdatedState(onOpenUser)
    return remember(viewModel) {
        MessageActions(
            onReply = { viewModel.setMode(ComposerMode.Reply(it)) },
            onEdit = { viewModel.setMode(ComposerMode.Edit(it)) },
            onDelete = viewModel::delete,
            onTogglePin = {},
            onReact = viewModel::react,
            onPromote = {},
            onToggleCover = {},
            onForward = {},
            // A reply can't carry a forwarded quotation: forwarding sends to a
            // conversation, never to a post.
            onOpenMessage = { _, _ -> },
            onOpenPerson = { message -> message.author?.handle?.takeIf { it.isNotBlank() }?.let(openUser) },
            onOpenEvent = {},
        )
    }
}

/**
 * The box under a post for writing a reply: the channel's own composer field,
 * with the reply/edit banner and the `@` picker above it. Text only, without
 * the channel's attachments and polls. A poll has nowhere to pin on a post.
 * Someone not in the room the post came from is told who can answer instead.
 */
@Composable
internal fun PostReplyBar(promotion: PromotionBlock, viewModel: PostRepliesViewModel) {
    val state = viewModel.state
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (!promotion.canReply) {
            Text(
                text = "Members of #${promotion.roomLabel} can reply here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(16.dp),
            )
            return@Column
        }
        var field by rememberDraftField(state.draft)
        ComposerBanner(
            replyingTo = (state.mode as? ComposerMode.Reply)?.message,
            editing = state.mode is ComposerMode.Edit,
            onCancel = { viewModel.setMode(ComposerMode.Fresh) },
        )
        MentionPicker(
            items = state.mentionResults,
            onPick = { item ->
                val (text, caret) = applyMention(field.text, field.selection.start, item.label)
                field = TextFieldValue(text, TextRange(caret))
                viewModel.onDraftChange(text)
                viewModel.rememberMention(item)
            },
        )
        Composer(
            field = field,
            attached = false,
            onFieldChange = { next ->
                field = next
                viewModel.onDraftChange(next.text)
                viewModel.searchMentions(mentionQuery(next.text, next.selection.start))
            },
            sending = state.sending,
            editing = state.mode is ComposerMode.Edit,
            error = state.sendError,
            onSend = { viewModel.send(promotion.roomId) },
            onEditLast = {},
            onOpenActions = null,
        )
    }
}
