package com.fabledsword.roundtable.notifications

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether message notifications on this phone show what was said, or only who
 * said something and where. On unless the member turns it off in Settings →
 * Privacy.
 *
 * Kept on the phone, not the account: it is about who can read this screen,
 * and the same member may want the words on a phone in their pocket and not on
 * a tablet on the kitchen table. (Browsers are pushed no message text at all.)
 */
@Singleton
class MessageTextSetting @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(prefs.getBoolean(KEY_SHOW, true))

    val showText: StateFlow<Boolean> = state.asStateFlow()

    fun set(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW, show).apply()
        state.value = show
    }

    private companion object {
        const val PREFS_NAME = "notification_privacy"
        const val KEY_SHOW = "show_message_text"
    }
}

/** The line a conversation shows in place of its messages when their text is hidden. */
internal fun unreadLine(unread: Int): String = if (unread <= 1) "New message" else "$unread new messages"
