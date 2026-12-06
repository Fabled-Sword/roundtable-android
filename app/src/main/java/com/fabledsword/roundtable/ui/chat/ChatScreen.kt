package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.common.ActionFab
import com.fabledsword.roundtable.ui.common.EmptyAction
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.retryAction
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import kotlinx.coroutines.launch

/** The Chat tab: the signed-in user's rooms, most-relevant first. Tapping a room
 *  opens its message view. */
@Composable
fun ChatScreen(
    header: HeaderActions,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onNewDm: () -> Unit,
    onNewGroup: () -> Unit,
    onOpenPromoted: () -> Unit,
    onOpenGroup: (groupId: String) -> Unit,
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val collapsed by viewModel.collapsed.collectAsStateWithLifecycle()
    // Grouping is pure and the list changes rarely; recomputing it on every
    // recomposition would be work done for a chevron turning.
    val sections = remember(state.rooms) { roomSections(state.rooms) }
    val actions = remember(viewModel) {
        RoomActions(
            onPin = viewModel::togglePin,
            onNotifyLevel = viewModel::setNotifyLevel,
            onLeave = viewModel::leave,
            onMoveUp = { viewModel.movePin(it, up = true) },
            onMoveDown = { viewModel.movePin(it, up = false) },
            onOpenGroup = onOpenGroup,
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Said out loud rather than left to the action vanishing. With no undo, a
    // mis-tap deserves evidence of what it just did.
    val markAllRead = {
        viewModel.markAllRead { cleared ->
            val what = if (cleared == 1) "conversation" else "conversations"
            scope.launch { snackbars.showSnackbar("Cleared $cleared $what") }
        }
    }
    Scaffold(
        topBar = {
            ChannelsTopBar(
                header = header,
                hasUnread = viewModel.hasUnread,
                onMarkAllRead = markAllRead,
            )
        },
        snackbarHost = { SnackbarHost(snackbars) },
        floatingActionButton = { NewConversationFab(onNewDm = onNewDm, onNewGroup = onNewGroup) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                RoomsOrReason(state, sections, collapsed, viewModel, actions, onOpenRoom, onOpenPromoted, onNewDm)
            }
        }
    }
}

/** The list, or the reason there isn't one. Split out of [ChatScreen] so that
 *  function stays the screen's frame — the same line RoomListPane.kt was drawn
 *  along. */
@Composable
@Suppress("LongParameterList")
private fun RoomsOrReason(
    state: ChatUiState,
    sections: RoomSections,
    collapsed: Set<String>,
    viewModel: ChatViewModel,
    actions: RoomActions,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onOpenPromoted: () -> Unit,
    onNewDm: () -> Unit,
) {
    val error = state.error
    val rosters by viewModel.rosters.collectAsStateWithLifecycle()
    when {
        state.loading && state.rooms.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
        error != null && state.rooms.isEmpty() -> EmptyState(
            icon = Icons.Outlined.CloudOff,
            title = "Couldn't load chats",
            subtitle = error,
            action = retryAction(viewModel::load),
        )
        state.rooms.isEmpty() -> EmptyState(
            icon = Icons.Outlined.Forum,
            title = "No conversations yet",
            subtitle = "Message someone to get things going.",
            action = EmptyAction("Message someone", onNewDm),
        )
        else -> RoomList(
            sections = sections,
            collapsed = collapsed,
            onToggleSpace = viewModel::toggleSpace,
            selfId = viewModel.selfId,
            baseUrl = viewModel.baseUrl,
            actions = actions,
            onOpenRoom = onOpenRoom,
            onOpenPromoted = onOpenPromoted,
            // Counts, not rosters: a row has space to say how many, never who.
            inVoice = rosters.mapValues { (_, people) -> people.size },
        )
    }
}

/**
 * The list's own header: the shared three, plus a way out of a list that lifts
 * unread rooms to the top.
 *
 * One of those rooms is always one nobody will ever open, and reading it to
 * dismiss it is a chore the list invented. The action sits in the context slot
 * rather than among the rows because it clears everything at once and there is
 * no undo — distance from the rows is what buys it the right to act without a
 * confirmation. Absent when nothing is marked, so it cannot be mis-tapped when
 * it would do nothing.
 */
@Composable
private fun ChannelsTopBar(header: HeaderActions, hasUnread: Boolean, onMarkAllRead: () -> Unit) {
    RoundtableTopBar(
        title = "Channels",
        actions = header,
        contextActions = if (hasUnread) {
            { MarkAllReadAction(onClick = onMarkAllRead) }
        } else {
            null
        },
    )
}

@Composable
private fun MarkAllReadAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.DoneAll, contentDescription = "Mark all read")
    }
}

@Composable
private fun NewConversationFab(onNewDm: () -> Unit, onNewGroup: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        // Labelled like every other screen's button (ActionFab), where it was a
        // bare "+". Its second choice says "group chat": the Groups screen's
        // "New group" makes a group, and two different things had one name.
        ActionFab(label = "New chat", onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            RoomMenuItem("New message") {
                open = false
                onNewDm()
            }
            RoomMenuItem("New group chat") {
                open = false
                onNewGroup()
            }
        }
    }
}
