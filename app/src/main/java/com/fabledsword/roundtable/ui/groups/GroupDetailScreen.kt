package com.fabledsword.roundtable.ui.groups

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Group
import com.fabledsword.roundtable.models.wire.GroupJoinRequest
import com.fabledsword.roundtable.models.wire.GroupMember
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.mediaUrl

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    onBack: () -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenFeed: (String, String) -> Unit,
    onEditGroup: (String) -> Unit,
    onAddMembers: (String) -> Unit,
    onDeleted: () -> Unit,
    onOpenRoom: (roomId: String, title: String) -> Unit,
    eventNav: GroupEventNav,
    viewModel: GroupDetailViewModel = hiltViewModel(),
    channels: GroupChannelsViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    var pendingDelete by remember { mutableStateOf(false) }
    // Held here rather than in the row, for the reason ChannelEdit is: a lazy
    // list disposes an item that scrolls away, and a confirmation should not
    // vanish because the list moved underneath it.
    var pendingOwner by remember { mutableStateOf<GroupMember?>(null) }
    // Reload on return so an edit made on the edit screen is reflected here.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }
    val actions = groupActions(
        viewModel = viewModel,
        group = state.group,
        onEditGroup = onEditGroup,
        onAddMembers = onAddMembers,
        onOpenRoom = onOpenRoom,
        onAskDelete = { pendingDelete = true },
    )
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text(state.group?.name ?: "Group") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        GroupDetailBody(
            state = state,
            baseUrl = viewModel.baseUrl,
            actions = actions,
            channels = channels,
            onRetry = viewModel::load,
            onChanged = viewModel::load,
            isAdmin = viewModel.isAdmin,
            onMakeOwner = { pendingOwner = it },
            onOpenUser = onOpenUser,
            onOpenFeed = onOpenFeed,
            eventNav = eventNav,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        )
    }
    GroupDetailDialogs(
        channels = channels,
        pendingOwner = pendingOwner,
        pendingDelete = pendingDelete,
        viewerIsOwner = state.group?.role == "owner",
        onReload = viewModel::load,
        onTransfer = viewModel::transferOwnership,
        onDelete = { viewModel.deleteGroup(onDeleted) },
        onDismissOwner = { pendingOwner = null },
        onDismissDelete = { pendingDelete = false },
    )
}

@Composable
private fun GroupDetailBody(
    state: GroupDetailUiState,
    baseUrl: String?,
    actions: GroupActions,
    channels: GroupChannelsViewModel,
    onRetry: () -> Unit,
    // Reloads the space after a channel changes. The same function as [onRetry]
    // today, and named separately anyway: one is "that failed, try again" and
    // the other is "that worked, the list is stale now". Collapsing them would
    // make the next reader guess which.
    onChanged: () -> Unit,
    isAdmin: Boolean,
    onMakeOwner: (GroupMember) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenFeed: (String, String) -> Unit,
    eventNav: GroupEventNav,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        val group = state.group
        when {
            state.loading && group == null -> LoadingPlaceholder(PlaceholderLayout.DETAIL)
            group == null -> DetailError(message = state.error, onRetry = onRetry)
            else -> GroupDetailContent(
                group = group,
                baseUrl = baseUrl,
                busy = state.busy,
                requested = state.requested,
                joinRequests = state.joinRequests,
                actions = actions,
                channels = channels,
                onChanged = onChanged,
                isAdmin = isAdmin,
                onMakeOwner = onMakeOwner,
                onOpenUser = onOpenUser,
                onOpenFeed = onOpenFeed,
                eventNav = eventNav,
            )
        }
    }
}

@Composable
private fun GroupDetailContent(
    group: Group,
    baseUrl: String?,
    busy: Boolean,
    requested: Boolean,
    joinRequests: List<GroupJoinRequest>,
    actions: GroupActions,
    channels: GroupChannelsViewModel,
    // Reloads the space. Arranging channels is the one channel change made from
    // a ROW rather than from a dialog, so it needs this here as well as at
    // ChannelDialogs — same callback, same reason: the channel list belongs to
    // GroupDetailViewModel and nothing else keeps a copy.
    onChanged: () -> Unit,
    isAdmin: Boolean,
    onMakeOwner: (GroupMember) -> Unit,
    onOpenUser: (String) -> Unit,
    onOpenFeed: (String, String) -> Unit,
    eventNav: GroupEventNav,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { GroupHeaderCard(group, baseUrl) }
        // Members only, like the channel list below: a group's posts are
        // promotions of its channels, and that conversation belongs to the
        // people in the space. Offering the door to someone the server will
        // turn away is an error screen with extra steps.
        if (group.isMember) {
            item {
                FilledTonalButton(
                    shape = ButtonShape,
                    onClick = { onOpenFeed(group.id, group.name) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) { Text("View group posts") }
            }
        }
        item { MembershipActions(group, busy, requested, actions) }
        // A space holds one or more chat channels. With exactly one it reads
        // like a single group chat. Its owner can
        // add, rename and remove them from here — see GroupChannelsSection.kt.
        if (group.isMember) {
            channelsSection(group, channels, onOpen = actions.onOpenChannel, onChanged = onChanged)
        }
        if (joinRequests.isNotEmpty()) {
            item {
                JoinRequestsSection(
                    requests = joinRequests,
                    busy = busy,
                    onAnswer = actions.onAnswerJoinRequest,
                )
            }
        }
        if (group.role == "owner") {
            item {
                OwnerActions(
                    busy = busy,
                    onAddMembers = actions.onAddMembers,
                    onEdit = actions.onEdit,
                    onDelete = actions.onDelete,
                )
            }
        }
        // Members-only Events block (mirrors the web GroupView <EventList :group-id>).
        if (group.isMember) {
            item {
                GroupEventsSection(
                    onOpenEvent = eventNav.onOpenEvent,
                    onNewEvent = { eventNav.onNewEvent(group.id) },
                    onSeeAll = { eventNav.onOpenCalendar(group.id) },
                )
            }
        }
        membersSection(
            group = group,
            baseUrl = baseUrl,
            actions = actions,
            onOpenUser = onOpenUser,
            isAdmin = isAdmin,
            onMakeOwner = onMakeOwner,
        )
    }
}

private fun LazyListScope.membersSection(
    group: Group,
    baseUrl: String?,
    actions: GroupActions,
    onOpenUser: (String) -> Unit,
    /** An instance admin may hand a space on without owning it — the only way
     *  to unstick one whose owner is suspended or gone. They may
     *  NOT remove members: that stays the owner's. */
    isAdmin: Boolean,
    onMakeOwner: (GroupMember) -> Unit,
) {
    item {
        Text(
            text = "Members",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    items(group.members, key = { it.id }) { member ->
        val isOwner = member.groupRole == "owner"
        MemberRow(
            member = member,
            baseUrl = baseUrl,
            onOpenUser = onOpenUser,
            canRemove = group.role == "owner" && !isOwner,
            canMakeOwner = (group.role == "owner" || isAdmin) && !isOwner,
            onRemove = { actions.onRemoveMember(member.id) },
            onMakeOwner = { onMakeOwner(member) },
        )
        HorizontalDivider()
    }
}

@Composable
private fun GroupHeaderCard(group: Group, baseUrl: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // The space's own picture, which the phone was never showing even though
        // the server has stored one since spaces existed and the room rail draws
        // it. Absent, nothing is drawn — a placeholder
        // tile here would just be a grey square with the name already under it.
        mediaUrl(baseUrl, group.avatarPath)?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(SPACE_PICTURE).clip(MaterialTheme.shapes.medium),
            )
        }
        Text(text = group.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        group.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(text = description, style = MaterialTheme.typography.bodyMedium)
        }
        val members = if (group.memberCount == 1) "1 member" else "${group.memberCount} members"
        val visibility = if (group.visibility == "private") "Private group" else "Public group"
        Text(
            text = "$visibility · $members",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun OwnerActions(
    busy: Boolean,
    onAddMembers: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            shape = ButtonShape,
            onClick = onAddMembers,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Add members")
        }
        OutlinedButton(shape = ButtonShape, onClick = onEdit, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Edit group")
        }
        TextButton(onClick = onDelete, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(text = "Delete group", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun MembershipActions(
    group: Group,
    busy: Boolean,
    requested: Boolean,
    actions: GroupActions,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (group.isMember) {
            // The owner can't leave (they'd orphan the group — server rejects it);
            // owner group management lands in a later slice.
            if (group.role != "owner") {
                OutlinedButton(shape = ButtonShape, onClick = actions.onLeave, enabled = !busy) { Text("Leave group") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "Mute this feed", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = group.feedMuted, onCheckedChange = { actions.onToggleMute() }, enabled = !busy)
            }
        } else {
            // Gated on joinPolicy, not visibility: a space can be listed in the
            // directory and still want to be asked first, and an invite-only
            // one has no self-serve way in at all.
            when {
                group.canJoinDirectly ->
                    Button(shape = ButtonShape, onClick = actions.onJoin, enabled = !busy) { Text("Join group") }
                group.canRequestJoin ->
                    Button(shape = ButtonShape, onClick = actions.onRequestJoin, enabled = !busy && !requested) {
                        Text(if (requested) "Asked" else "Ask to join")
                    }
                else -> Text(
                    text = "Invite only — the owner starts the conversation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MemberRow(
    member: GroupMember,
    baseUrl: String?,
    onOpenUser: (String) -> Unit,
    canRemove: Boolean,
    canMakeOwner: Boolean,
    onRemove: () -> Unit,
    onMakeOwner: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenUser(member.handle) }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MemberAvatar(
            url = mediaUrl(baseUrl, member.avatarPath),
            initial = member.displayName.trim().firstOrNull(),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = member.displayName.takeIf { it.isNotBlank() } ?: "@${member.handle}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = "@${member.handle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (member.groupRole == "owner") {
            Text(
                text = "Owner",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        } else if (canRemove || canMakeOwner) {
            GroupMemberActions(
                member = member,
                canRemove = canRemove,
                canMakeOwner = canMakeOwner,
                onRemove = onRemove,
                onMakeOwner = onMakeOwner,
            )
        }
    }
}

@Composable
private fun MemberAvatar(url: String?, initial: Char?) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(text = initial?.uppercase() ?: "?", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun DetailError(message: String?, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = message ?: "Something went wrong.", style = MaterialTheme.typography.bodyMedium)
        Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
    }
}

/** Big enough to be the space's face at the top of its own screen, and squared
 *  off rather than round: a circle is this app's shape for a PERSON. */
private val SPACE_PICTURE = 72.dp
