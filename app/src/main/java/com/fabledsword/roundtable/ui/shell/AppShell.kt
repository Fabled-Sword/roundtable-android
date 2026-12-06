package com.fabledsword.roundtable.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.fabledsword.roundtable.emoji.quickReactions
import com.fabledsword.roundtable.nav.ChatRoomView
import com.fabledsword.roundtable.nav.RoundtableNavGraph
import com.fabledsword.roundtable.nav.Settings
import com.fabledsword.roundtable.nav.UserProfile
import com.fabledsword.roundtable.ui.announcements.AnnouncementRibbon
import com.fabledsword.roundtable.ui.chat.ChatBadgeViewModel
import com.fabledsword.roundtable.ui.chat.PendingShare
import com.fabledsword.roundtable.ui.chat.VoiceCallViewModel
import com.fabledsword.roundtable.ui.common.LocalEmojiRegistry
import com.fabledsword.roundtable.ui.common.LocalGoldStars
import com.fabledsword.roundtable.ui.common.LocalQuickReactions
import com.fabledsword.roundtable.ui.common.QuickReactions
import com.fabledsword.roundtable.ui.update.AutomaticUpdate
import com.fabledsword.roundtable.ui.welcome.WelcomeGate
import kotlinx.coroutines.launch

/**
 * The signed-in app shell: the nav graph behind a drawer of destinations.
 *
 * There is no bottom bar. The old HOME/CHAT tab split was the pre-255 two-surface
 * shape, and it stopped describing the product once a post became a promoted
 * chat message: conversation is where everything starts, and the stream is one
 * place you can go from there — not a peer surface to swap between.
 *
 * So conversations ARE the main view, and everything else is in the drawer. The
 * web's persistent rail carries destinations and channels together; on a phone
 * the channel list is already the screen, so the drawer carries what that screen
 * doesn't.
 */
@Composable
fun RoundtableApp(
    navController: NavHostController,
    startDestination: Any,
    badgeViewModel: ChatBadgeViewModel = hiltViewModel(),
    headerViewModel: AppHeaderViewModel = hiltViewModel(),
    emojiViewModel: EmojiRegistryViewModel = hiltViewModel(),
    voiceViewModel: VoiceCallViewModel = hiltViewModel(),
) {
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination?.asDestination()
    val chatUnread by badgeViewModel.count.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    // `current != null` means a top-level destination, i.e. signed in.
    SignedInNotices(signedIn = current != null, navController = navController) {
        ProvideEmoji(emojiViewModel) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                // Auth and detail screens get no drawer gesture: there is nowhere to
                // go from a login form, and a detail screen's Back is its way out.
                gesturesEnabled = current != null,
                drawerContent = {
                    AppDrawer(
                        current = current,
                        chatUnread = chatUnread,
                        header = headerViewModel,
                        actions = drawerActions(navController) { scope.launch { drawerState.close() } },
                    )
                },
            ) {
                // The room whose screen is open renders its own in-call panel, so the
                // strip stands down there and everywhere else follows the call.
                val callRoomOnScreen = entry
                    ?.takeIf { it.destination.hasRoute(ChatRoomView::class) }
                    ?.toRoute<ChatRoomView>()?.roomId
                val call by voiceViewModel.state.collectAsStateWithLifecycle()
                val stripVisible = call.roomId != null && call.roomId != callRoomOnScreen
                Column(modifier = Modifier.fillMaxSize()) {
                    // Above the nav graph, so a notice takes real height and pushes
                    // every screen down rather than covering the top of one. It is
                    // here rather than inside a view because "the server restarts in
                    // ten minutes" is most useful to whoever is mid-sentence in a
                    // channel.
                    AnnouncementRibbon()
                    RoundtableNavGraph(
                        navController = navController,
                        startDestination = startDestination,
                        onOpenDrawer = { scope.launch { drawerState.open() } },
                        // With the strip holding the bottom edge (and its inset), the
                        // screens above must not ALSO pad for the navigation bar, or
                        // every bottom bar floats a navbar-height above the strip.
                        modifier = Modifier.weight(1f).then(
                            if (stripVisible) {
                                Modifier.consumeWindowInsets(WindowInsets.navigationBars)
                            } else {
                                Modifier
                            },
                        ),
                    )
                    if (stripVisible) {
                        GlobalCallStrip(
                            currentRoomId = callRoomOnScreen,
                            onOpen = { roomId, title ->
                                navController.navigate(ChatRoomView(roomId, title)) { launchSingleTop = true }
                            },
                            viewModel = voiceViewModel,
                        )
                    }
                }
            }
        }
    }
}

/**
 * What the app has to tell a signed-in member wherever they are: the welcome
 * disclosure, and news of the app's own update. Mounted around the whole shell
 * rather than on a screen, so being in the app is enough; a member who lives in
 * one channel is exactly who these must still reach. Neither shows over a login
 * form, where nobody they apply to could act on them.
 *
 * A Box so the update's snackbar sits over every screen (see AutomaticUpdate).
 */
@Composable
private fun SignedInNotices(signedIn: Boolean, navController: NavHostController, content: @Composable () -> Unit) {
    if (signedIn) WelcomeGate()
    Box(modifier = Modifier.fillMaxSize()) {
        content()
        if (signedIn) AutomaticUpdate()
    }
    // Something shared from another app, waiting for a conversation. Only once
    // signed in: there is nowhere to put it before then, and it waits.
    if (signedIn) {
        PendingShare(onOpen = { roomId, title -> navController.navigate(ChatRoomView(roomId, title)) })
    }
}

/**
 * The two emoji facts the whole signed-in tree reads, provided once.
 *
 * Both are composition locals for the same reason: a `:shortcode:` can appear
 * anywhere text does, and the quick reaction row can be opened from anywhere a
 * reaction can start — so threading either one through the tree would be worse
 * than the drift it prevents.
 *
 * A wrapper rather than eight lines inside [RoundtableApp], which detekt caps at
 * sixty and which is already the app's whole frame.
 */
@Composable
private fun ProvideEmoji(viewModel: EmojiRegistryViewModel, content: @Composable () -> Unit) {
    val registry by viewModel.registry.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    // Padded to six here, at the edge of the UI — the store keeps the deeper
    // history, which the picker's own "Recent" section wants in full.
    val quick = remember(recent) { QuickReactions(quickReactions(recent), viewModel::record) }
    val goldStars by viewModel.goldStars.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        LocalEmojiRegistry provides registry,
        LocalQuickReactions provides quick,
        LocalGoldStars provides goldStars,
        content = content,
    )
}

/** Which drawer destination this screen sits under, or null for a screen that
 *  isn't one (auth, and every detail view reached by pushing). */
private fun NavDestination.asDestination(): Destination? {
    // An open room counts as Channels. It is a pushed screen, but it is also
    // where you actually live in this app — so it highlights that entry and, more
    // to the point, keeps the edge-swipe that every other main surface has.
    if (hasRoute(ChatRoomView::class)) return Destination.CHAT
    return Destination.entries.firstOrNull { dest -> hierarchy.any { it.hasRoute(dest.route::class) } }
}

/** The drawer's destinations, your profile and settings, each closing the
 *  drawer on the way. Your profile opens as others see it; editing is a tap
 *  further in. */
private fun drawerActions(navController: NavHostController, close: () -> Unit) = DrawerActions(
    onSelect = { dest ->
        close()
        navigateToDestination(navController, dest)
    },
    onProfile = {
        close()
        navController.navigate(UserProfile())
    },
    onSettings = {
        close()
        navController.navigate(Settings)
    },
)

private fun navigateToDestination(navController: NavHostController, dest: Destination) {
    navController.navigate(dest.route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
