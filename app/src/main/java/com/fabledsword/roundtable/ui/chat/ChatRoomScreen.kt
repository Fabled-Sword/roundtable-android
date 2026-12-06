package com.fabledsword.roundtable.ui.chat

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.chat.autoplays
import com.fabledsword.roundtable.chat.continuesGroup
import com.fabledsword.roundtable.chat.dividerLabel
import com.fabledsword.roundtable.chat.isPause
import com.fabledsword.roundtable.chat.needsDivider
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.rememberReducedMotion
import com.fabledsword.roundtable.ui.common.retryAction
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.clockTime

/** Live message history + composer for one room: incoming messages, others' typing
 *  caption, and a "Seen" marker under the viewer's latest message. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    onBack: () -> Unit,
    onPromote: (roomId: String, messageId: String) -> Unit,
    onAskPoll: (roomId: String) -> Unit,
    onOpenGallery: (roomId: String, title: String) -> Unit,
    // Following a forwarded quotation back to where it was said.
    onOpenMessage: (roomId: String, messageId: String) -> Unit,
    // A poll that became a calendar event links to it.
    onOpenEvent: (eventId: String) -> Unit,
    // A promoted message's chip opens the post it became part of.
    onOpenPost: (postId: String) -> Unit,
    // Where tapping a face can take you: that person's profile, or the DM this
    // screen just opened with them.
    personNav: PersonNav,
    viewModel: ChatRoomViewModel = hiltViewModel(),
    // A second ViewModel on the same nav entry, owning the lenses over this
    // room's messages: the pinned rail, poll votes, gathered replies.
    // ChatRoomViewModel is at detekt's function ceiling, and the split is honest
    // anyway — that one owns the timeline, this one owns the ways of reading it.
    lensesViewModel: RoomLensesViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    // Say when this room is on screen, so a reaction landing on a message the
    // viewer is watching does not also ring a bell about it.
    ViewingRoomEffect(viewModel.connected, viewModel::announceViewing)
    // The message waiting for a destination, if the sheet is open. Screen state
    // rather than model state: ChatRoomViewModel is at detekt's function ceiling,
    // and a picker that closes when you leave is what a picker should do.
    var forwardFor by remember { mutableStateOf<ChatMessage?>(null) }
    // Draws the person sheet and hands back the way to open it.
    val openPerson = rememberPersonSheet(viewModel.baseUrl, viewModel.selfId, personNav)
    val actions = rememberMessageActions(
        viewModel,
        lensesViewModel,
        onPromote = { messageId -> onPromote(viewModel.roomId, messageId) },
        onForward = { forwardFor = it },
        onOpenMessage = onOpenMessage,
        onOpenPerson = { message -> message.author?.let { openPerson(it, message.id) } },
        onOpenEvent = onOpenEvent,
        onOpenPost = onOpenPost,
    )
    ForwardHost(forwardFor) { forwardFor = null }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text(viewModel.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Every channel has a gallery, main space included — one
                    // consistent rule.
                    IconButton(onClick = { onOpenGallery(viewModel.roomId, viewModel.title) }) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Photos in this channel")
                    }
                    VoiceCallButton(roomId = viewModel.roomId, roomName = viewModel.title)
                },
            )
        },
        bottomBar = {
            RoomBottomBar(
                state = state,
                viewModel = viewModel,
                onAskPoll = { onAskPoll(viewModel.roomId) },
            )
        },
    ) { padding ->
        // The transcript is the drop target, not the one-line composer under it:
        // somebody dragging a file in has the whole conversation on screen and
        // no reason to aim at the smallest part of it.
        // Dropped, not sent. A drop lands in the draft the same way a pick
        // does — one behaviour for "this file is going in my next message",
        // however it got chosen.
        AttachDropZone(
            onImage = { viewModel.composer.attach(it, asFile = false) },
            onFile = { viewModel.composer.attach(it, asFile = true) },
        ) {
            RoomBody(
                state = state,
                viewModel = viewModel,
                actions = actions,
                lenses = lensesViewModel,
                // A call's roster has faces but no message behind them, so the
                // sheet opens on the person alone — report belongs to a thing
                // that was said.
                onOpenPerson = { openPerson(it, null) },
                modifier = Modifier.fillMaxSize().padding(padding),
            )
        }
    }
}

/**
 * The picker for sending a message somewhere else.
 *
 * A forward lands in ANOTHER room, so there is nothing on this screen to show
 * for it — a toast is the whole confirmation, the same way VoiceCallBar reports
 * something that happened off-screen.
 */
@Composable
private fun ForwardHost(target: ChatMessage?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val message = target ?: return
    ForwardSheet(
        message = message,
        onSent = { room -> Toast.makeText(context, "Forwarded to $room", Toast.LENGTH_SHORT).show() },
        onDismiss = onDismiss,
    )
}

/** Voice bar, pinned rail, and the timeline (or whatever stands in for it while
 *  it loads, fails, or has nothing to show yet). */
@Composable
private fun RoomBody(
    state: ChatRoomUiState,
    viewModel: ChatRoomViewModel,
    actions: MessageActions,
    lenses: RoomLensesViewModel,
    onOpenPerson: (Author) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        VoiceCallBar(
            roomId = viewModel.roomId,
            canModerate = state.canModerate,
            onOpenPerson = onOpenPerson,
        )
        PinnedRail(lenses = lenses, onOpenEvent = actions.onOpenEvent)
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            val error = state.error
            when {
                state.loading && state.messages.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
                error != null && state.messages.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = "Couldn't load messages",
                    subtitle = error,
                    action = retryAction(viewModel::load),
                )
                state.messages.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "No messages yet",
                    subtitle = "It's quiet here — say something to get things going.",
                )
                else -> MessageList(
                    state,
                    viewModel.baseUrl,
                    viewModel.selfId,
                    actions,
                    lenses,
                    viewModel::loadOlder,
                    viewModel.targetMessageId,
                    viewModel::locate,
                )
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun MessageList(
    state: ChatRoomUiState,
    baseUrl: String?,
    selfId: String?,
    actions: MessageActions,
    lenses: RoomLensesViewModel,
    onLoadOlder: () -> Unit,
    // The message a notification named, if this room was opened by one.
    targetId: String?,
    // Loads history if it has to, and says where the message ended up.
    locate: suspend (String) -> Int,
) {
    val listState = rememberLazyListState()
    val count = state.messages.size
    val shouldLoadOlder by remember(count) {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            count > 0 && last >= count - PREFETCH_DISTANCE
        }
    }
    LaunchedEffect(shouldLoadOlder) { if (shouldLoadOlder) onLoadOlder() }
    // Where the room opens (the "New" line, when there is one) and what it
    // follows afterwards — see rememberRoomLanding for the precedence.
    val unreadId = rememberRoomLanding(
        listState, state.messages, state.unreadAt, selfId,
        targetId = targetId, locate = locate,
    )
    // Asked once for the whole transcript rather than per row. A device that
    // says stop animating gets no autoplay at all — see chat/AutoplayWindow.kt
    // for why that is an off switch rather than a smaller window.
    val reducedMotion = rememberReducedMotion()
    // Going to a message and getting back from it — see MessageJumpState.
    val jump = rememberMessageJump(listState, locate)
    val thread = remember(jump) { ThreadNav(onJump = jump::jump) }
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(state = listState, reverseLayout = true, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(state.messages, key = { _, m -> m.id }) { index, message ->
                // The list is newest-first and drawn reversed, so the message
                // ABOVE this one on screen is the next one along.
                val older = state.messages.getOrNull(index + 1)
                // WRAPPED IN A COLUMN, and it has to be.
                //
                // One Column, not bare siblings. A lazy item that emits
                // several roots has each measured as its own placeable and
                // stacked along the list's main axis — the axis reverseLayout
                // REVERSES — so the date divider would land BELOW its own
                // message, and the "New" line and "Seen" label would invert
                // the same way. A Column lays its children out itself, so the
                // emission order is the visual order whichever way the list
                // is stacked.
                Column {
                    if (needsDivider(older, message)) TimeDivider(dividerLabel(message.createdAt))
                    // A long silence on the same day, shown as room rather
                    // than a rule (chat/MessageGroups isPause).
                    if (isPause(older, message)) Spacer(modifier = Modifier.height(PAUSE_SPACE))
                    if (message.id == unreadId) UnreadDivider()
                    MessageRow(
                        message = message,
                        baseUrl = baseUrl,
                        isOwn = message.author?.id == selfId,
                        canModerate = state.canModerate,
                        actions = actions,
                        lenses = lenses,
                        thread = thread,
                        delivery = deliveryOf(state, message.id),
                        localImage = state.pendingImages[message.id],
                        pendingFile = state.pendingFiles[message.id],
                        // The "New" line draws a rule across the transcript, and a
                        // run must not span it: the messages under the line would
                        // arrive with no name on them, which is the half a
                        // returning reader is actually here to read.
                        grouped = message.id != unreadId && continuesGroup(older, message),
                        // The list is newest-first, so this index IS the
                        // distance from the newest message — no arithmetic at
                        // the call site, which is where an off-by-one hides.
                        autoplay = autoplays(index, reducedMotion),
                    )
                    // Emitted last, so with the Column above it now genuinely
                    // sits just under the viewer's latest message.
                    val seen = state.seenLabel
                    if (seen != null && message.id == state.lastOwnMessageId) SeenRow(seen)
                }
            }
            if (state.loadingMore) item { LoadingOlderRow() }
        }
        // Null while the reader is at the end; otherwise what has arrived since
        // they left it, which is what the way down offers to show them.
        MessageJumpOverlay(jump, missed = rememberMissedCount(listState, state.messages))
    }
}

// Tall enough to read, short enough that one picture doesn't take the room.

private const val PREFETCH_DISTANCE = 5

/** Where a message is between the composer and the server. */
enum class Delivery { SENT, PENDING, FAILED }

private fun deliveryOf(state: ChatRoomUiState, id: String): Delivery = when (id) {
    in state.failed -> Delivery.FAILED
    in state.pending -> Delivery.PENDING
    else -> Delivery.SENT
}

/** A message still owed to the server has no meaningful time yet — it happens
 *  when it lands, not when it was typed — so it says where it is instead of
 *  showing a timestamp that will change. */
internal fun deliveryLabel(delivery: Delivery, createdAt: String): String = when (delivery) {
    Delivery.PENDING -> "Sending…"
    Delivery.FAILED -> "Not sent"
    // The TIME OF DAY, not "1w". The date is on the divider above and is the
    // same for everything under it, so a relative stamp here said the coarser
    // half of what the divider already said.
    //
    // No `now`: an absolute time never needs recomputing, so the byline does
    // not watch a clock at all. The other two arms are constant strings.
    Delivery.SENT -> clockTime(createdAt)
}

// The room a long pause leaves before the message after it.
private val PAUSE_SPACE = 20.dp
