package com.fabledsword.roundtable.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.R
import com.fabledsword.roundtable.nav.Calendar
import com.fabledsword.roundtable.nav.Chat
import com.fabledsword.roundtable.nav.Groups
import com.fabledsword.roundtable.nav.Invites
import com.fabledsword.roundtable.nav.Moderation
import com.fabledsword.roundtable.nav.Promoted
import com.fabledsword.roundtable.nav.Rules
import com.fabledsword.roundtable.nav.Welcome
import com.fabledsword.roundtable.ui.chat.MemberAvatar

/**
 * Where the drawer can take you, in the order and the groups it shows them.
 *
 * Channels first because that is the main view — and "Channels" rather than
 * "Conversations", which named the surface after what happens on it instead of
 * what is on it.
 *
 * Promoted stays a destination AND is pinned at the head of the channel list,
 * where people look for it. It still carries no channel marker in either place:
 * it is a view over promotions from every channel, not a channel itself, and
 * styling it as one is the costume the web removed when it retired a fake
 * `#general`.
 */
internal enum class Destination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val section: DrawerSection,
) {
    CHAT(Chat, "Channels", Icons.AutoMirrored.Outlined.Chat, DrawerSection.PLACES),
    PROMOTED(Promoted, "Promoted", Icons.Outlined.AutoAwesome, DrawerSection.PLACES),
    GROUPS(Groups, "Groups", Icons.Outlined.Groups, DrawerSection.PLACES),
    CALENDAR(Calendar(), "Calendar", Icons.Outlined.DateRange, DrawerSection.PLACES),
    RULES(Rules, "Community rules", Icons.Outlined.Info, DrawerSection.COMMUNITY),
    // Beside the rules on purpose: one says what the community asks of
    // you, the other what the software does to your things.
    WELCOME(Welcome, "Your things", Icons.Outlined.PrivacyTip, DrawerSection.COMMUNITY),
    INVITES(Invites, "Invite friends", Icons.Outlined.Share, DrawerSection.COMMUNITY),
    MODERATION(Moderation, "Moderation", Icons.Outlined.Shield, DrawerSection.MODERATION),
}

/**
 * The drawer's groups. Places are where the conversation happens; the
 * community section is about the place itself; moderation is offered only to
 * someone who can moderate something — absent rather than disabled for
 * everyone else, because a row that only ever refuses is worse than no row.
 * Which queues it then shows is decided again inside, because the three are
 * gated separately.
 */
internal enum class DrawerSection(val heading: String?, val moderatorOnly: Boolean = false) {
    PLACES(heading = null),
    COMMUNITY(heading = "This community"),
    MODERATION(heading = "Moderating", moderatorOnly = true),
}

/** Where the drawer's own controls lead. Each closes the drawer first. */
internal class DrawerActions(
    val onSelect: (Destination) -> Unit,
    val onProfile: () -> Unit,
    val onSettings: () -> Unit,
)

/**
 * The drawer, laid out like the web's rail: the community it is (its mark and
 * name, in its accent), then you (an identity card that opens your profile,
 * with settings at its end), then where you can go, grouped.
 *
 * The identity card is the only place your avatar appears in the app's chrome,
 * which is the web's rule too: one picture, beside the name it belongs to.
 */
@Composable
internal fun AppDrawer(
    current: Destination?,
    chatUnread: Int,
    header: AppHeaderViewModel,
    actions: DrawerActions,
) {
    val siteName by header.siteName.collectAsStateWithLifecycle()
    val identity by header.identity.collectAsStateWithLifecycle()
    ModalDrawerSheet {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            CommunityHeading(siteName)
            IdentityCard(identity = identity, onProfile = actions.onProfile, onSettings = actions.onSettings)
            DrawerSection.entries
                .filter { header.canModerate || !it.moderatorOnly }
                .forEach { section ->
                    SectionHeading(section.heading)
                    Destination.entries.filter { it.section == section }.forEach { dest ->
                        DestinationRow(
                            dest = dest,
                            selected = dest == current,
                            unread = if (dest == Destination.CHAT) chatUnread else 0,
                            onClick = { actions.onSelect(dest) },
                        )
                    }
                }
        }
    }
}

/** The community's mark and name, both in its accent. The name is the
 *  community's, not the product's, so a rebranded instance introduces itself. */
@Composable
private fun CommunityHeading(siteName: String) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_roundtable_mark),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
        )
        Text(
            text = siteName,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** You: avatar, name and either your status or your handle. The card opens
 *  your profile as others see it (editing is a tap further in); the cog at its
 *  end opens settings. */
@Composable
private fun IdentityCard(
    identity: HeaderIdentity,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
) {
    Surface(
        onClick = onProfile,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MemberAvatar(url = identity.avatarUrl, initial = identity.initial.firstOrNull())
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = identity.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val second = identity.status ?: identity.handle.takeIf { it.isNotBlank() }?.let { "@$it" }
                if (second != null) {
                    Text(
                        text = second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings")
            }
        }
    }
}

@Composable
private fun SectionHeading(heading: String?) {
    if (heading == null) {
        Spacer(modifier = Modifier.height(12.dp))
        return
    }
    Text(
        text = heading,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp),
    )
}

/**
 * One destination. The current one is marked by a short accent bar at its left
 * edge on a quiet fill, as on the web — not by an accent outline, which this app
 * already uses for focus, and not by Material's tinted pill.
 */
@Composable
private fun DestinationRow(
    dest: Destination,
    selected: Boolean,
    unread: Int,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        label = { Text(dest.label) },
        icon = { Icon(dest.icon, contentDescription = null) },
        badge = {
            if (unread > 0) Badge { Text(if (unread > UNREAD_CAP) "$UNREAD_CAP+" else "$unread") }
        },
        shape = MaterialTheme.shapes.small,
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            selectedIconColor = accent,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = Modifier
            .height(48.dp)
            .drawWithContent {
                drawContent()
                if (selected) {
                    val inset = size.height * MARKER_INSET
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(0f, inset),
                        size = Size(MARKER_WIDTH.toPx(), size.height - inset * 2),
                        cornerRadius = CornerRadius(MARKER_WIDTH.toPx()),
                    )
                }
            },
    )
}

private val MARKER_WIDTH = 3.dp

// How far the marker stops short of the row's top and bottom, as a fraction of
// its height.
private const val MARKER_INSET = 0.25f

private const val UNREAD_CAP = 99
