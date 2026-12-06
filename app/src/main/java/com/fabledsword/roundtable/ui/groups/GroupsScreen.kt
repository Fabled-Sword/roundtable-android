package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupInvitation
import com.fabledsword.roundtable.ui.common.ActionFab
import com.fabledsword.roundtable.ui.common.EmptyAction
import com.fabledsword.roundtable.ui.common.EmptyState
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.common.retryAction
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import com.fabledsword.roundtable.ui.theme.ButtonShape

/** Opens the queue of member-proposed spaces. Shown only to holders of
 *  approve_groups — for anyone else the proposals don't exist, so the queue
 *  would be a dead end. */
@Composable
private fun ReviewQueueButton(onClick: () -> Unit) {
    // A word, not a bare tick: an unlabelled check mark in the header read as
    // "done" rather than "proposals to answer". Neutral,
    // because it is chrome and the accent marks where you are.
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
    ) {
        Text("Review")
    }
}

/** The shared header, plus the review entry for anyone who can answer
 *  proposals. Hidden otherwise: a pending group doesn't exist for them, so the
 *  queue would always be empty. */
@Composable
private fun GroupsTopBar(header: HeaderActions, canReview: Boolean, onReview: () -> Unit) {
    RoundtableTopBar(
        title = "Groups",
        actions = header,
        contextActions = if (canReview) {
            { ReviewQueueButton(onReview) }
        } else {
            null
        },
    )
}

@Composable
fun GroupsScreen(
    header: HeaderActions,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: () -> Unit,
    onReviewGroups: () -> Unit,
    viewModel: GroupsViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    // Reload on return so a group just created (or joined/left) is reflected.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    Scaffold(
        topBar = { GroupsTopBar(header, state.canReview, onReviewGroups) },
        floatingActionButton = {
            // Withheld entirely when the instance doesn't allow member-proposed
            // spaces. A button that 403s tells you the same thing a moment
            // later and worse — the server publishes the policy so
            // the client can do this.
            if (state.canPropose) {
                ActionFab(label = "New group", onClick = onCreateGroup)
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.loading && state.groups.isEmpty() -> LoadingPlaceholder(PlaceholderLayout.ROWS)
                state.error != null && state.groups.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.CloudOff,
                    title = "Couldn't load groups",
                    subtitle = state.error,
                    action = retryAction(viewModel::load),
                )
                state.groups.isEmpty() && state.invitations.isEmpty() -> EmptyState(
                    icon = Icons.Outlined.Groups,
                    title = "No groups yet",
                    // Offered only where members may propose one; elsewhere the
                    // groups are the moderators' to make, and joining is the way in.
                    subtitle = if (state.canPropose) {
                        "Groups are smaller circles inside the community."
                    } else {
                        "Groups you join or are invited to will appear here."
                    },
                    action = if (state.canPropose) EmptyAction("Start a group", onCreateGroup) else null,
                )
                else -> GroupsList(
                    groups = state.groups,
                    invitations = state.invitations,
                    answeringId = state.answeringId,
                    onOpenGroup = onOpenGroup,
                    onAnswer = { invitation, accept ->
                        viewModel.answerInvitation(invitation, accept, onOpenGroup)
                    },
                )
            }
        }
    }
}

@Composable
private fun GroupsList(
    groups: List<Group>,
    invitations: List<GroupInvitation>,
    answeringId: String?,
    onOpenGroup: (String) -> Unit,
    onAnswer: (GroupInvitation, Boolean) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Bottom inset so the "New group" FAB doesn't cover the last row.
        contentPadding = PaddingValues(bottom = 88.dp),
    ) {
        if (invitations.isNotEmpty()) {
            item {
                Text(
                    text = "You've been invited",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
                )
            }
            items(invitations, key = { "invite-" + it.id }) { invitation ->
                InvitationRow(
                    invitation = invitation,
                    busy = answeringId != null,
                    onAnswer = { accept -> onAnswer(invitation, accept) },
                )
                HorizontalDivider()
            }
        }
        items(groups, key = { it.id }) { group ->
            GroupRow(group = group, onClick = { onOpenGroup(group.id) })
            HorizontalDivider()
        }
    }
}

/** An unanswered invitation. Nothing of the space has reached this person yet;
 *  accepting is what makes them a member. */
@Composable
private fun InvitationRow(
    invitation: GroupInvitation,
    busy: Boolean,
    onAnswer: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = invitation.group.name, style = MaterialTheme.typography.titleMedium)
        invitation.invitedBy?.let { inviter ->
            Text(
                text = "from ${inviter.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        invitation.group.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        invitation.message?.takeIf { it.isNotBlank() }?.let { note ->
            Text(text = note, style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = ButtonShape, onClick = { onAnswer(true) }, enabled = !busy) { Text("Accept") }
            TextButton(onClick = { onAnswer(false) }, enabled = !busy) { Text("Decline") }
        }
    }
}

@Composable
private fun GroupRow(group: Group, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = group.name, style = MaterialTheme.typography.titleMedium)
        group.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = groupMeta(group),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun groupMeta(group: Group): String {
    val members = if (group.memberCount == 1) "1 member" else "${group.memberCount} members"
    // Plain words: "listed" was the directory's word for it, not a member's.
    val visibility = if (group.visibility == "private") "private" else "public"
    val mine = if (group.isMember) " · joined" else ""
    // Only its own creator ever sees a non-active space, so this is telling
    // them what became of their proposal.
    val review = when {
        group.isPending -> " · awaiting review"
        group.isRejected -> " · not approved"
        else -> ""
    }
    return "$members · $visibility$mine$review"
}
