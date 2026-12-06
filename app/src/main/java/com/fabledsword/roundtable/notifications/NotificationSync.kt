package com.fabledsword.roundtable.notifications

import android.content.Context
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.NotificationItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Decides what the shade should say, by asking the server rather than by
 * trusting what arrived on the socket.
 *
 * **One path for both triggers.** A live frame and a reconnect both just mean
 * "go and look" — which removes the duplicate problem entirely. A socket frame
 * carries no id, so a service that posted straight from it would have no way to
 * know, after a drop and a catch-up, whether it had already announced that one.
 * Asking the server makes the answer the server's `read` state, which is the
 * only copy that survives a reboot.
 *
 * It also means a notification raised while the phone was unreachable is not
 * lost. The server's realtime fan-out is `pg_notify` — fire-and-forget to
 * whoever is connected — so nothing replays a frame you missed. The row is
 * still there and still unread, and that is what this reads.
 */
@Singleton
class NotificationSync @Inject constructor(
    private val notifications: NotificationsRepository,
    private val authStore: AuthStore,
    private val poster: NotificationPoster,
) {

    /**
     * Announce anything unread that hasn't been announced yet.
     *
     * Failure is silent on purpose: this runs on a reconnect, and a reconnect is
     * exactly when a request is most likely to lose a race with a
     * still-settling network. The next trigger tries again, and the in-app list
     * is unaffected either way.
     */
    suspend fun catchUp(context: Context) {
        val page = runCatching { notifications.page(null) }.getOrNull() ?: return
        val since = authStore.lastNotifiedAt.value
        val fresh = page.items.filter { !it.read && isNewerThan(it, since) }
        if (fresh.isEmpty()) return
        // Being named in a chat message is already in the shade, as a line of
        // that conversation's notification (ConversationNotifier). The row
        // still counts as announced, so the marker moves past it.
        announce(context, fresh.filterNot(::inConversation))
        // The list is newest-first, so the head is the high-water mark.
        fresh.firstOrNull()?.createdAt?.takeIf { it.isNotBlank() }?.let(authStore::setLastNotifiedAt)
    }

    /** A handful get their own line; a pile gets one line saying how big it is.
     *
     *  Coming back from a day offline should not be forty separate buzzes — that
     *  is how people turn notifications off altogether. */
    private fun announce(context: Context, fresh: List<NotificationItem>) {
        if (fresh.size <= INDIVIDUAL_LIMIT) {
            // Oldest first, so the newest ends up on top of the shade.
            fresh.reversed().forEach { poster.post(context, it) }
        } else {
            poster.postSummary(context, fresh.size)
        }
    }

    private fun inConversation(item: NotificationItem): Boolean =
        item.kind == "mention" && item.sourceType == "message"

    /** String comparison is correct here and not laziness: `created_at` is an ISO
     *  8601 UTC timestamp from Postgres, which sorts lexicographically. A null
     *  marker means nothing has been announced on this device yet. */
    private fun isNewerThan(item: NotificationItem, since: String?): Boolean =
        since == null || item.createdAt > since

    private companion object {
        const val INDIVIDUAL_LIMIT = 3
    }
}
