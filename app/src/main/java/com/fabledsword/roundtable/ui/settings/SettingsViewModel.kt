package com.fabledsword.roundtable.ui.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.blocks.BlockRegistry
import com.fabledsword.roundtable.models.wire.BlockedMember
import com.fabledsword.roundtable.models.wire.NotificationPrefs
import com.fabledsword.roundtable.notifications.ConversationNotifier
import com.fabledsword.roundtable.notifications.MessageTextSetting
import com.fabledsword.roundtable.profile.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App settings: theme mode, the notification preferences, background delivery,
 *  message text in notifications, and sign out. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val auth: AuthController,
    private val authStore: AuthStore,
    private val blocks: BlockRegistry,
    private val profile: ProfileRepository,
    private val messageText: MessageTextSetting,
    private val conversations: ConversationNotifier,
) : ViewModel() {

    /**
     * The two account-level notification preferences.
     *
     * Seeded from the signed-in user and written on CHANGE — not behind the
     * profile form's Save button with the display name and bio. Neither is
     * identity, and flipping a notification setting should not be a profile
     * write.
     *
     * Optimistic, like every other row on this screen. A switch that lags feels
     * broken, and the failure case puts it back.
     */
    var emailDigest by mutableStateOf(auth.currentUser()?.emailDigestEnabled ?: true)
        private set

    val themeMode: StateFlow<String> = authStore.themeMode

    /** Who this member has blocked. Straight from the registry, so unblocking
     *  here quiets the list and un-quiets the rooms in the same breath. */
    val blocked: StateFlow<List<BlockedMember>> = blocks.members

    fun unblock(userId: String) {
        viewModelScope.launch { runCatching { blocks.unblock(userId) } }
    }

    val backgroundDelivery: StateFlow<Boolean> = authStore.backgroundDelivery

    fun setThemeMode(mode: String) = authStore.setThemeMode(mode)

    fun setBackgroundDelivery(enabled: Boolean) = authStore.setBackgroundDelivery(enabled)

    /** Whether message notifications on this phone show what was said. */
    val showMessageText: StateFlow<Boolean> = messageText.showText

    /** Changes it, and redraws the conversations already in the shade to match,
     *  quietly. [context] is the application's, for the notification manager. */
    fun setShowMessageText(show: Boolean, context: Context) {
        messageText.set(show)
        viewModelScope.launch { conversations.sync(context.applicationContext) }
    }

    // Named onXChange, not setX: `var emailDigest` with a private setter already
    // generates setEmailDigest(Z)V on the JVM, so a function by that name is a
    // platform declaration clash. The profile form these moved from used the
    // same convention.
    fun onEmailDigestChange(enabled: Boolean) {
        val previous = emailDigest
        emailDigest = enabled
        savePrefs { emailDigest = previous }
    }

    /**
     * Writes ONLY the digest, because it is the only preference this screen
     * shows. PATCH updates the keys it is given, so sending `web_push_enabled`
     * from here would write back whatever value this view model happened to
     * cache at construction — clobbering a change made in a browser since.
     *
     * [rollback] restores the switch when the write fails.
     */
    private fun savePrefs(rollback: () -> Unit) {
        viewModelScope.launch {
            runCatching { profile.updatePrefs(NotificationPrefs(emailDigest)) }
                .onFailure { rollback() }
        }
    }

    fun signOut(onDone: () -> Unit) {
        viewModelScope.launch {
            auth.signOut()
            onDone()
        }
    }
}
