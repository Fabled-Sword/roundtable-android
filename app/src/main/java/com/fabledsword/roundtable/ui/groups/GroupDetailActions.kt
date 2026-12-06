package com.fabledsword.roundtable.ui.groups

import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupChannel

/** The group action callbacks, grouped to keep the content signature small.
 *  Edit/delete/remove-member are owner-only (surfaced only when the viewer owns
 *  the group). */
data class GroupActions(
    val onJoin: () -> Unit,
    // Only reachable when joinPolicy is `request` — the owner answers each ask.
    val onRequestJoin: () -> Unit,
    val onLeave: () -> Unit,
    val onToggleMute: () -> Unit,
    val onEdit: () -> Unit,
    val onDelete: () -> Unit,
    val onAddMembers: () -> Unit,
    val onRemoveMember: (String) -> Unit,
    val onAnswerJoinRequest: (String, Boolean) -> Unit,
    val onOpenChannel: (GroupChannel) -> Unit,
)

/** Navigation for the group's Events section: open an event (id + occurrence),
 *  start a new event scoped to the group, or open the full group calendar. */
data class GroupEventNav(
    val onOpenEvent: (String, String?) -> Unit,
    val onNewEvent: (String) -> Unit,
    val onOpenCalendar: (String) -> Unit,
)

/**
 * Wire the space's callbacks to the view model.
 *
 * Beside the class it builds rather than inside the screen, which detekt's
 * sixty-line ceiling had outgrown twice over — and it reads better here anyway:
 * one place says what every control on the space's page actually does.
 *
 * [onAskDelete] is the exception that proves the shape. Deleting a space needs
 * a confirmation, and that confirmation's state lives in the screen, so this
 * raises the question rather than answering it.
 */
internal fun groupActions(
    viewModel: GroupDetailViewModel,
    group: Group?,
    onEditGroup: (String) -> Unit,
    onAddMembers: (String) -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    onAskDelete: () -> Unit,
) = GroupActions(
    onJoin = viewModel::join,
    onRequestJoin = viewModel::requestJoin,
    onLeave = viewModel::leave,
    onToggleMute = viewModel::toggleMute,
    onEdit = { group?.let { onEditGroup(it.id) } },
    onDelete = onAskDelete,
    onAddMembers = { group?.let { onAddMembers(it.id) } },
    onRemoveMember = viewModel::removeMember,
    onAnswerJoinRequest = viewModel::answerJoinRequest,
    onOpenChannel = { channel -> onOpenRoom(channel.id, channel.name ?: group?.name.orEmpty()) },
)
