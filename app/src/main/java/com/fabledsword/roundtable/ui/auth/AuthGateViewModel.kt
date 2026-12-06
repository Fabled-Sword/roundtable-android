package com.fabledsword.roundtable.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.SuspensionBus
import com.fabledsword.roundtable.nav.Chat
import com.fabledsword.roundtable.nav.Join
import com.fabledsword.roundtable.nav.Login
import com.fabledsword.roundtable.nav.ServerUrl
import com.fabledsword.roundtable.nav.Suspended
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Resolves the root NavHost start destination from persisted auth state:
 *   pending invite      -> Join   (a tapped invite link, highest priority)
 *   no base URL         -> ServerUrl
 *   base URL, no cookie -> Login
 *   cookie, suspended   -> Suspended (signed in, and allowed nothing else)
 *   cookie present      -> Chat (the conversation surface is the main view)
 * Emits null while resolving (UI shows a spinner). Two flows drive WARM
 * re-routing, for the two things that can change what screen the app belongs on
 * while it is already running: [pendingInvite] when an invite link is tapped,
 * and [exiled] when a suspension lands.
 */
@HiltViewModel
class AuthGateViewModel @Inject constructor(
    private val authStore: AuthStore,
    private val auth: AuthController,
    suspensions: SuspensionBus,
) : ViewModel() {

    private val internalStart = MutableStateFlow<Any?>(null)
    val startDestination: StateFlow<Any?> = internalStart.asStateFlow()

    val pendingInvite: StateFlow<String?> = authStore.pendingInvite

    /**
     * A suspension has landed on the open app.
     *
     * Straight through from the interceptor that saw the refusal — the server is
     * the authority here, and this is it speaking. The screen it routes to
     * re-asks `/me` on arrival, so the persisted user is corrected too and a
     * later cold start resolves to the same place.
     */
    val exiled: SharedFlow<Unit> = suspensions.exiled

    init {
        viewModelScope.launch {
            val snapshot = authStore.persisted()
            internalStart.value =
                when {
                    !snapshot.pendingInvite.isNullOrEmpty() -> Join
                    snapshot.baseUrl.isNullOrEmpty() -> ServerUrl
                    snapshot.sessionCookie.isNullOrEmpty() -> Login
                    // Read from the persisted user rather than the network, so
                    // a cold start opens on the right screen instead of opening
                    // on the app and correcting itself. The stored user is
                    // rewritten by the `/me` every sign-in hydrates, and again
                    // by SuspendedScreen while it is open.
                    //
                    // A suspension landing while the app is ALREADY running is
                    // not this branch's problem — the first refused call routes
                    // them, via [exiled] below.
                    auth.currentUser()?.suspension != null -> Suspended
                    else -> Chat
                }
        }
    }
}
