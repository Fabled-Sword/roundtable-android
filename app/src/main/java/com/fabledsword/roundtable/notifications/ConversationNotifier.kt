package com.fabledsword.roundtable.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.fabledsword.roundtable.MainActivity
import com.fabledsword.roundtable.api.ChatApi
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.chat.lastMessagePreview
import com.fabledsword.roundtable.chat.roomTitle
import com.fabledsword.roundtable.models.wire.ConversationAlert
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Instant
import retrofit2.Retrofit
import retrofit2.create
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One notification per unread conversation, showing who said what.
 *
 * The server decides which conversations belong in the shade (chat/alerts.py:
 * direct messages, rooms set to every message, and messages naming you, unless
 * the room is silenced or you have it open). [sync] reads that list and makes
 * the shade match it:
 * - a conversation in the list is posted, or updated in place;
 * - a conversation that left the list, because it was read here or on any other
 *   device, is removed.
 *
 * It buzzes only when a conversation has a message it has not announced
 * before. Re-reading the list after a reconnect, or after a read elsewhere,
 * updates quietly.
 */
@Singleton
class ConversationNotifier @Inject constructor(
    retrofit: Retrofit,
    private val auth: AuthController,
    private val messageText: MessageTextSetting,
) {
    private val chat: ChatApi = retrofit.create()

    // A nudge and a reconnect can arrive together. One sync at a time, so two
    // never read the same "announced" marker and both buzz for one message.
    private val turn = Mutex()

    // Replies typed into a notification that did not reach the server, by room,
    // shown in that conversation until it is read or a reply gets through.
    private val unsent = ConcurrentHashMap<String, String>()

    /**
     * Brings the shade in line with the server's list. A failed request changes
     * nothing: the next nudge or reconnect asks again.
     */
    suspend fun sync(context: Context) {
        turn.withLock { reconcile(context) }
    }

    private suspend fun reconcile(context: Context) {
        val alerts = runCatching { chat.conversationAlerts().items }.getOrNull() ?: return
        val manager = NotificationManagerCompat.from(context)
        val announced = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val listed = alerts.map { it.room.id }.toSet()
        val shown = shownRooms(context).toSet()
        shown.filterNot { it in listed }.forEach { roomId ->
            manager.cancel(roomId, NOTIFICATION_ID)
            announced.edit().remove(roomId).apply()
            unsent.remove(roomId)
        }
        ensureChannel(context)
        // They said no to notifications; the app's own lists still have it all.
        if (!manager.areNotificationsEnabled()) return
        alerts.forEach { alert ->
            val newest = alert.messages.lastOrNull()?.id ?: return@forEach
            val fresh = announced.getString(alert.room.id, null) != newest
            // Nothing new, and not in the shade: they swiped it away or tapped
            // it. It stays gone until someone says something else.
            if (!fresh && alert.room.id !in shown) return@forEach
            manager.notify(alert.room.id, NOTIFICATION_ID, build(context, alert, newest, fresh))
            announced.edit().putString(alert.room.id, newest).apply()
        }
    }

    private fun build(context: Context, alert: ConversationAlert, newest: String, fresh: Boolean): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setNumber(alert.unread)
            .setContentIntent(openIntent(context, alert, newest))
            .addAction(ConversationActionReceiver.replyAction(context, alert.room.id))
            .addAction(ConversationActionReceiver.markReadAction(context, alert.room.id))
            .setAutoCancel(true)
            // Updating a conversation with nothing new in it stays quiet.
            .setOnlyAlertOnce(!fresh)
            .setWhen(epochMillis(alert.messages.last().createdAt))
            // On a locked phone whose owner told Android to hide sensitive
            // content, this stands in: no names, no words.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(concealed(context, alert.unread))
        if (messageText.showText.value) {
            builder.setStyle(style(alert))
        } else {
            // Who and where, not what (Settings → Privacy).
            val failed = if (unsent.containsKey(alert.room.id)) " · a reply was not sent" else ""
            builder.setContentTitle(roomTitle(alert.room, auth.currentUser()?.id))
                .setContentText(unreadLine(alert.unread) + failed)
        }
        return builder.build()
    }

    private fun style(alert: ConversationAlert): NotificationCompat.MessagingStyle {
        val self = auth.currentUser()
        val style = NotificationCompat.MessagingStyle(
            Person.Builder().setName("You").setKey(self?.id ?: "self").build(),
        )
        // A direct message between two people is titled by the sender's name on
        // each line already; anything bigger is a room and needs its name.
        val group = alert.room.kind != "dm" || alert.room.members.size > 2
        if (group) style.setConversationTitle(roomTitle(alert.room, self?.id)).setGroupConversation(true)
        alert.messages.forEach { message ->
            val author = message.author
            val sender = Person.Builder()
                .setName(author?.displayName?.takeIf { it.isNotBlank() } ?: "Someone")
                .setKey(author?.id)
                .build()
            style.addMessage(lastMessagePreview(message), epochMillis(message.createdAt), sender)
        }
        // A null sender is the member themselves, in MessagingStyle.
        unsent[alert.room.id]?.let { style.addMessage("Not sent: $it", System.currentTimeMillis(), null as Person?) }
        return style
    }

    /** Opens the room at the newest message the notification shows. */
    private fun openIntent(context: Context, alert: ConversationAlert, newest: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_ROOM_ID, alert.room.id)
            .putExtra(EXTRA_ROOM_TITLE, roomTitle(alert.room, auth.currentUser()?.id))
            .putExtra(EXTRA_MESSAGE_ID, newest)
        // One request code per room, so two conversations' taps never share (and
        // overwrite) one PendingIntent.
        return PendingIntent.getActivity(
            context,
            alert.room.id.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** A reply from the notification reached the server. */
    fun replySent(roomId: String) {
        unsent.remove(roomId)
    }

    /** A reply from the notification did not reach the server; the next sync
     *  shows it in the conversation, marked as not sent. */
    fun replyFailed(roomId: String, text: String) {
        unsent[roomId] = text
    }

    /**
     * Takes one conversation out of the shade now, for Mark read. Its newest
     * message stays recorded as announced, so it returns only with a new one.
     */
    suspend fun dismiss(context: Context, roomId: String) {
        turn.withLock {
            NotificationManagerCompat.from(context).cancel(roomId, NOTIFICATION_ID)
            unsent.remove(roomId)
        }
    }

    /**
     * Removes every conversation from the shade. For signing out, and for
     * turning background delivery off: with no connection, nothing would ever
     * clear them once they are read.
     */
    suspend fun clear(context: Context) = turn.withLock {
        val manager = NotificationManagerCompat.from(context)
        shownRooms(context).forEach { manager.cancel(it, NOTIFICATION_ID) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        unsent.clear()
    }

    /** The rooms this notifier has in the shade now, by tag. */
    private fun shownRooms(context: Context): List<String> =
        context.getSystemService(NotificationManager::class.java)
            ?.activeNotifications
            ?.filter { it.id == NOTIFICATION_ID }
            ?.mapNotNull { it.tag }
            .orEmpty()

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            // Its own channel, separate from "activity", so a member can let
            // messages pop up and make sound while badges and reactions stay quiet,
            // or the other way round, in the system's own settings.
            NotificationChannel(CHANNEL_ID, "Messages", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Direct messages, messages that name you, and rooms set to every message." },
        )
    }

    companion object {
        /** The lock-screen stand-in for a conversation: that there is something, not who or what. */
        private fun concealed(context: Context, unread: Int): Notification =
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle(unreadLine(unread))
                .build()

        /** The conversation a tapped notification asks MainActivity to open, or null. */
        fun conversationIn(intent: Intent?): OpenConversation? {
            val roomId = intent?.getStringExtra(EXTRA_ROOM_ID) ?: return null
            return OpenConversation(
                roomId = roomId,
                title = intent.getStringExtra(EXTRA_ROOM_TITLE).orEmpty(),
                messageId = intent.getStringExtra(EXTRA_MESSAGE_ID),
            )
        }

        private const val EXTRA_ROOM_ID = "com.fabledsword.roundtable.ROOM_ID"
        private const val EXTRA_ROOM_TITLE = "com.fabledsword.roundtable.ROOM_TITLE"
        private const val EXTRA_MESSAGE_ID = "com.fabledsword.roundtable.MESSAGE_ID"

        private const val CHANNEL_ID = "messages"
        // Every conversation shares this id and is told apart by its tag, the
        // room id, so one room's notification is replaced rather than duplicated.
        private const val NOTIFICATION_ID = 4301
        // The newest message announced per room, so a restart doesn't buzz again
        // for conversations already in the shade.
        private const val PREFS_NAME = "conversation_alerts"
    }
}

/** A conversation to open, at [messageId] when there is one. */
data class OpenConversation(val roomId: String, val title: String, val messageId: String?)

private fun epochMillis(iso: String): Long =
    runCatching { Instant.parse(iso).toEpochMilliseconds() }.getOrDefault(System.currentTimeMillis())
