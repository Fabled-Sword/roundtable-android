package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.feed.visibleReactions
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ReactionSummary
import com.fabledsword.roundtable.ui.common.LocalGoldStars
import com.fabledsword.roundtable.ui.common.ReactorsSheet
import com.fabledsword.roundtable.ui.feed.ReactionChip

/** Per-message action callbacks, bundled so row composables stay small.
 *
 *  Suppressed rather than split: this class IS the answer to a long parameter
 *  list, and capping the bundle would only push the callbacks back into the
 *  signatures it exists to keep short. */
@Immutable
@Suppress("LongParameterList")
class MessageActions(
    val onReply: (ChatMessage) -> Unit,
    val onEdit: (ChatMessage) -> Unit,
    val onDelete: (ChatMessage) -> Unit,
    val onTogglePin: (ChatMessage) -> Unit,
    val onReact: (ChatMessage, String) -> Unit,
    val onPromote: (ChatMessage) -> Unit,
    val onToggleCover: (ChatMessage) -> Unit,
    val onForward: (ChatMessage) -> Unit,
    // Not an action ON a message but one taken FROM one: following a forwarded
    // quotation back to where it was said. It rides here because the row that
    // draws the card already has this bundle, and threading a nav lambda down
    // five composables to reach it would be five signatures longer.
    val onOpenMessage: (roomId: String, messageId: String) -> Unit,
    // Likewise not an action on the message but on the PERSON who sent it: the
    // sheet the transcript opens when you tap a face. It rides here for the same
    // reason as onOpenMessage — the row that draws the avatar already has this
    // bundle.
    val onOpenPerson: (ChatMessage) -> Unit,
    // Following a poll to the calendar event it became. Rides here for the same
    // reason as onOpenMessage.
    val onOpenEvent: (eventId: String) -> Unit,
    // Following a message's "Promoted" chip to the post it became part of.
    // Rides here for the same reason as onOpenMessage.
    val onOpenPost: (postId: String) -> Unit = {},
)

/** Build the per-message action holder wired to [viewModel], capturing
 *  [onPromote] live so the remembered holder always calls the latest nav
 *  lambda. */
@Composable
internal fun rememberMessageActions(
    viewModel: ChatRoomViewModel,
    lenses: RoomLensesViewModel,
    onPromote: (messageId: String) -> Unit,
    onForward: (ChatMessage) -> Unit,
    onOpenMessage: (roomId: String, messageId: String) -> Unit,
    onOpenPerson: (ChatMessage) -> Unit,
    onOpenEvent: (eventId: String) -> Unit,
    onOpenPost: (postId: String) -> Unit,
): MessageActions {
    val promote by rememberUpdatedState(onPromote)
    // Forwarding opens a sheet the SCREEN owns, not state on a view model:
    // ChatRoomViewModel is at detekt's function ceiling, and a picker that
    // closes when you leave the screen is what it should do anyway.
    val forward by rememberUpdatedState(onForward)
    val openMessage by rememberUpdatedState(onOpenMessage)
    // Opens a sheet the SCREEN owns, the same way forwarding does.
    val openPerson by rememberUpdatedState(onOpenPerson)
    val openEvent by rememberUpdatedState(onOpenEvent)
    val openPost by rememberUpdatedState(onOpenPost)
    return remember(viewModel, lenses) {
        MessageActions(
            onReply = { viewModel.composer.setComposer(ComposerMode.Reply(it)) },
            onEdit = { viewModel.composer.setComposer(ComposerMode.Edit(it)) },
            onDelete = viewModel::deleteMessage,
            // Pinning belongs to the lenses model, which owns the pinned rail.
            onTogglePin = lenses::togglePin,
            onReact = viewModel::react,
            onPromote = { promote(it.id) },
            onToggleCover = viewModel::toggleCover,
            onForward = { forward(it) },
            onOpenMessage = { roomId, messageId -> openMessage(roomId, messageId) },
            onOpenPerson = { openPerson(it) },
            onOpenEvent = { openEvent(it) },
            onOpenPost = { openPost(it) },
        )
    }
}

/**
 * A message's reaction chips: tap to toggle, long-press to see who.
 *
 * No ＋ here any more: adding one lives in the message sheet, because the
 * button sat under EVERY message and spent a row of the transcript's height on
 * an affordance most messages never use. What is left is content — what people
 * said about the message — so a message nobody has reacted to renders nothing
 * at all rather than an empty row waiting to be used.
 *
 * The sheet's state is held HERE, per message, rather than up in the screen:
 * the chips are drawn inside a LazyColumn item, and a single sheet hoisted to
 * the screen would need the message id threading back down to it for no gain.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MessageReactions(
    messageId: String,
    reactions: List<ReactionSummary>,
    onReact: (String) -> Unit,
) {
    if (reactions.isEmpty()) return
    var reactorsFor by remember { mutableStateOf<String?>(null) }
    reactorsFor?.let { emoji ->
        ReactorsSheet(
            targetType = ReactionTarget.MESSAGE,
            targetId = messageId,
            emoji = emoji,
            onDismiss = { reactorsFor = null },
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        visibleReactions(reactions, LocalGoldStars.current.enabled).forEach { reaction ->
            ReactionChip(
                emoji = reaction.emoji,
                count = reaction.count,
                selected = reaction.you,
                onClick = { onReact(reaction.emoji) },
                onLongClick = { reactorsFor = reaction.emoji },
            )
        }
    }
}
