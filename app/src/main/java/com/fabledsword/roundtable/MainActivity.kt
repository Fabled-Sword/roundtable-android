package com.fabledsword.roundtable

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.rememberNavController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.SsoRedirect
import com.fabledsword.roundtable.auth.SsoRedirectBus
import com.fabledsword.roundtable.auth.parseInviteLink
import com.fabledsword.roundtable.nav.ChatRoomView
import com.fabledsword.roundtable.nav.Join
import com.fabledsword.roundtable.nav.Suspended
import com.fabledsword.roundtable.notifications.ConversationNotifier
import com.fabledsword.roundtable.notifications.OpenConversation
import com.fabledsword.roundtable.ui.auth.AuthGateViewModel
import com.fabledsword.roundtable.ui.shell.RoundtableApp
import com.fabledsword.roundtable.ui.shell.rememberCustomTabUriHandler
import com.fabledsword.roundtable.ui.theme.RoundtableTheme
import com.fabledsword.roundtable.resilience.LaunchGuard
import com.fabledsword.roundtable.resilience.SafeModeActivity
import com.fabledsword.roundtable.share.ShareInbox
import com.fabledsword.roundtable.share.sharedContent
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // singleTask (see the manifest): the SSO Custom Tab's roundtable://auth redirect
    // AND tapped roundtable://invite links are delivered here via onNewIntent.
    //
    // Lazy, so injecting builds nothing before the safe-mode check below.
    @Inject
    lateinit var ssoRedirectBusLazy: Lazy<SsoRedirectBus>

    @Inject
    lateinit var authStoreLazy: Lazy<AuthStore>

    @Inject
    lateinit var shareInboxLazy: Lazy<ShareInbox>

    private val ssoRedirectBus: SsoRedirectBus get() = ssoRedirectBusLazy.get()

    // A conversation notification that was tapped, waiting for the navigation
    // host to exist (a cold start) or to act on it (the app was open).
    private val openConversation = MutableStateFlow<OpenConversation?>(null)
    private val authStore: AuthStore get() = authStoreLazy.get()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A crash-looping launch goes to safe mode instead.
        // The launcher icon still opens this activity, so the check is here.
        if (LaunchGuard.safeMode) {
            SafeModeActivity.open(this)
            finish()
            return
        }
        enableEdgeToEdge()
        handleDeepLink(intent)
        // Only on a fresh start: after a rotation the intent is the same one,
        // already acted on, and opening the room again would stack it twice.
        if (savedInstanceState == null) {
            openConversation.value = ConversationNotifier.conversationIn(intent)
            sharedContent(intent)?.let(shareInboxLazy.get()::receive)
        }
        setContent {
            val themeMode by authStore.themeMode.collectAsStateWithLifecycle()
            val brandAccent by authStore.brandAccent.collectAsStateWithLifecycle()
            val brandSecondary by authStore.brandSecondary.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            RoundtableTheme(
                darkTheme = darkTheme,
                brandAccent = brandAccent,
                brandSecondary = brandSecondary,
            ) {
                // Route every in-content link + card tap through a Custom Tab.
                CompositionLocalProvider(LocalUriHandler provides rememberCustomTabUriHandler()) {
                    RootGate(openConversation = openConversation)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
        ConversationNotifier.conversationIn(intent)?.let { openConversation.value = it }
        sharedContent(intent)?.let(shareInboxLazy.get()::receive)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        val raw = uri.toString()
        // Both custom-scheme links share the "roundtable" scheme; the host disambiguates.
        if (uri.host == "invite") {
            parseInviteLink(raw)?.let { link ->
                authStore.setBaseUrl(link.server)
                authStore.setPendingInvite(link.token)
            }
        } else {
            SsoRedirect.parse(raw)?.let(ssoRedirectBus::publish)
        }
    }
}

@Composable
private fun RootGate(
    openConversation: MutableStateFlow<OpenConversation?>,
    gate: AuthGateViewModel = hiltViewModel(),
) {
    val start by gate.startDestination.collectAsStateWithLifecycle()
    val destination = start
    if (destination == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        val navController = rememberNavController()
        // Warm invite: an invite tapped while running flips pendingInvite → route to
        // Join. drop(1) skips the initial value, which the start destination already
        // reflects (cold-start invites open on Join directly).
        LaunchedEffect(Unit) {
            gate.pendingInvite.drop(1).collect { token ->
                if (token != null) {
                    navController.navigate(Join) {
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
        // A tapped conversation notification opens the room at its newest
        // message, over whatever was on screen, so Back returns there.
        LaunchedEffect(Unit) {
            openConversation.filterNotNull().collect { open ->
                openConversation.value = null
                navController.navigate(ChatRoomView(open.roomId, open.title, open.messageId)) {
                    launchSingleTop = true
                }
            }
        }
        // A suspension landing on the open app. Everything the member can still
        // do is on that one screen, so this pops the back stack rather than
        // stacking over it — a Back out of a suspension into the app they no
        // longer have would be a worse lie than the refusals this replaces.
        LaunchedEffect(Unit) {
            gate.exiled.collect {
                navController.navigate(Suspended) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
        RoundtableApp(navController = navController, startDestination = destination)
    }
}
