package com.fabledsword.roundtable.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.canModerateSomething
import com.fabledsword.roundtable.notifications.NotificationsRepository
import com.fabledsword.roundtable.util.mediaUrl
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Who is signed in, for the drawer's identity card, and the unread-notification
 *  count for the top bar's bell. The identity is derived from the persisted user
 *  JSON so a profile edit reflects without a relaunch; the unread count is
 *  refreshed on resume ([refreshUnread]) — polling, not push. */
@HiltViewModel
class AppHeaderViewModel @Inject constructor(
    private val auth: AuthController,
    private val notifications: NotificationsRepository,
    authStore: AuthStore,
) : ViewModel() {

    // Captured once: the signed-in server, used to build the absolute avatar URL.
    private val base: String? = authStore.baseUrl.value

    /**
     * Whether the drawer offers Moderation at all.
     *
     * Read once at construction, like [base]: capabilities arrive with the
     * session and a change to them means a new session anyway. It is the OR of
     * the three queues' gates — which of them the viewer actually gets is
     * decided again inside ModerationScreen, because they are gated separately.
     */
    val canModerate: Boolean = auth.currentUser()?.canModerateSomething() == true

    val identity: StateFlow<HeaderIdentity> =
        authStore.userJson
            .map { current() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, current())

    // Straight through from the store, which is where it persists — so the
    // drawer opens wearing the community's name on a cold start rather than
    // ours, then a flicker once /api/config answers.
    val siteName: StateFlow<String> = authStore.siteName

    private val unreadFlow = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = unreadFlow.asStateFlow()

    init {
        refreshUnread()
    }

    /** Re-fetch the unread count (call on resume; a failure leaves the last value). */
    fun refreshUnread() {
        viewModelScope.launch {
            runCatching { notifications.unreadCount() }.onSuccess { unreadFlow.value = it }
        }
    }

    private fun current(): HeaderIdentity {
        val user = auth.currentUser()
        return HeaderIdentity(
            name = user?.displayName.orEmpty(),
            handle = user?.handle.orEmpty(),
            status = user?.statusText?.takeIf { it.isNotBlank() },
            avatarUrl = mediaUrl(base, user?.avatarPath),
            initial = user?.displayName?.trim()?.firstOrNull()?.uppercase() ?: "?",
        )
    }
}

/** The signed-in member as the drawer shows them. [initial] stands in for the
 *  picture when there is none. */
data class HeaderIdentity(
    val name: String,
    val handle: String,
    val status: String?,
    val avatarUrl: String?,
    val initial: String,
)
