package com.fabledsword.roundtable.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * The Reply and Mark read buttons on a conversation's notification.
 *
 * Both run without opening the app. The work is a network call, so the
 * receiver holds the broadcast open (`goAsync`) until it lands and then
 * re-reads the conversation list, which is what clears the notification: a
 * reply marks the room read for its sender, exactly as sending from the app
 * does, so the room leaves the list.
 *
 * A reply that cannot be sent stays in the notification, marked as not sent,
 * rather than vanishing with the words in it.
 */
@AndroidEntryPoint
class ConversationActionReceiver : BroadcastReceiver() {

    @Inject lateinit var chat: ChatRepository

    @Inject lateinit var conversations: ConversationNotifier

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val roomId = intent.getStringExtra(EXTRA_ROOM_ID) ?: return
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_REPLY -> reply(context, roomId, replyText(intent))
                    ACTION_MARK_READ -> markRead(context, roomId)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun reply(context: Context, roomId: String, text: String?) {
        if (text.isNullOrBlank()) {
            conversations.sync(context)
            return
        }
        runCatching { chat.send(roomId, text) }
            .onSuccess { conversations.replySent(roomId) }
            .onFailure {
                Timber.w(it, "notification reply: not sent")
                conversations.replyFailed(roomId, text)
            }
        conversations.sync(context)
    }

    private suspend fun markRead(context: Context, roomId: String) {
        // Cleared at once, whatever the server says: the button was pressed. A
        // read that did not reach the server leaves the room unread elsewhere,
        // and this phone shows it again when someone next says something.
        conversations.dismiss(context, roomId)
        runCatching { chat.markRead(roomId) }
            .onFailure { Timber.w(it, "notification mark read: not sent") }
    }

    companion object {
        private const val ACTION_REPLY = "com.fabledsword.roundtable.CONVERSATION_REPLY"
        private const val ACTION_MARK_READ = "com.fabledsword.roundtable.CONVERSATION_MARK_READ"
        private const val EXTRA_ROOM_ID = "com.fabledsword.roundtable.ROOM_ID"
        private const val KEY_REPLY = "reply"

        /** The Reply button: a text field in the notification itself. */
        fun replyAction(context: Context, roomId: String): NotificationCompat.Action {
            val input = RemoteInput.Builder(KEY_REPLY).setLabel("Reply").build()
            return NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_send,
                "Reply",
                // Mutable, because the system writes the typed reply into it.
                broadcast(context, ACTION_REPLY, roomId, PendingIntent.FLAG_MUTABLE),
            )
                .addRemoteInput(input)
                .setAllowGeneratedReplies(true)
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                .setShowsUserInterface(false)
                .build()
        }

        fun markReadAction(context: Context, roomId: String): NotificationCompat.Action =
            NotificationCompat.Action.Builder(
                android.R.drawable.ic_menu_view,
                "Mark read",
                broadcast(context, ACTION_MARK_READ, roomId, PendingIntent.FLAG_IMMUTABLE),
            )
                .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ)
                .setShowsUserInterface(false)
                .build()

        private fun broadcast(context: Context, action: String, roomId: String, mutability: Int): PendingIntent {
            val intent = Intent(context, ConversationActionReceiver::class.java)
                .setAction(action)
                .putExtra(EXTRA_ROOM_ID, roomId)
            // One request code per room and button, so no two share (and
            // overwrite) a PendingIntent.
            return PendingIntent.getBroadcast(
                context,
                (action + roomId).hashCode(),
                intent,
                mutability or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private fun replyText(intent: Intent): String? =
            RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString()?.trim()
    }
}
