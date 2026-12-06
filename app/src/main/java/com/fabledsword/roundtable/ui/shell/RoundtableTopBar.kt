package com.fabledsword.roundtable.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

/** The shared top header for the main tabs: the menu, the screen's title, what
 *  this screen offers, a seam, then search and notifications. Callbacks come
 *  from the nav graph via [HeaderActions].
 *
 *  You are not on it. Your avatar, name and the way to your profile and settings
 *  are in the drawer's identity card, as on the web, where the avatar is shown
 *  once beside the name it belongs to. On a phone that also leaves the bar room
 *  for a screen's own actions without crowding the title.
 *
 *  A detail screen (the chat room, a group) keeps its own bar with a back arrow
 *  and no shared three, so there is nothing there for a seam to divide — this
 *  is the tab header only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoundtableTopBar(
    title: String,
    actions: HeaderActions,
    // What THIS screen offers, drawn before the shared three and cut off from
    // them by [ContextSeam]. Defaulted to nothing, so a screen that offers
    // nothing gets a header identical to every other one — and no lone divider.
    contextActions: (@Composable () -> Unit)? = null,
    viewModel: AppHeaderViewModel = hiltViewModel(),
) {
    val unread by viewModel.unreadCount.collectAsStateWithLifecycle()
    // Refresh the badge whenever a tab hosting this bar resumes (e.g. back from the
    // notifications screen) — polling, no push.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshUnread() }
    // Header + a Pewter hairline beneath it: an explicit seam against the content
    // below, in place of the Material scroll-elevation shadow (design system: flat).
    Column {
        TopAppBar(
            colors = roundtableTopBarColors(),
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = actions.onMenu) {
                    Icon(Icons.Outlined.Menu, contentDescription = "Open navigation")
                }
            },
            actions = {
                if (contextActions != null) {
                    contextActions()
                    ContextSeam()
                }
                IconButton(onClick = actions.onSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search")
                }
                NotificationsAction(unread = unread, onClick = actions.onNotifications)
            },
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The seam between what this screen offers and what the app always offers.
 *  Drawn only when there is something to its left: a divider standing on its
 *  own reads as an action that failed to load. */
@Composable
private fun ContextSeam() {
    VerticalDivider(
        modifier = Modifier.height(SEAM_HEIGHT).padding(horizontal = 4.dp),
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

private val SEAM_HEIGHT = 24.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsAction(unread: Int, onClick: () -> Unit) {
    BadgedBox(
        badge = {
            if (unread > 0) {
                Badge { Text(if (unread > UNREAD_CAP) "$UNREAD_CAP+" else "$unread") }
            }
        },
    ) {
        IconButton(onClick = onClick) {
            Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
        }
    }
}

private const val UNREAD_CAP = 99

/** Header action callbacks, bundled to keep the top-bar param list small. */
data class HeaderActions(
    val onMenu: () -> Unit,
    val onSearch: () -> Unit,
    val onNotifications: () -> Unit,
)
