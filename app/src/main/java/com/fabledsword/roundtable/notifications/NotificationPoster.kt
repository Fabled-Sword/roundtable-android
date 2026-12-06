package com.fabledsword.roundtable.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.fabledsword.roundtable.MainActivity
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.NotificationItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns a delivered frame into a notification in the shade.
 *
 * Separate from [DeliveryService] so the copy and the posting rules can be
 * tested without standing up a Service, and so the same posting path is
 * available if anything else ever needs it.
 */
@Singleton
class NotificationPoster @Inject constructor(
    // The shade says who is talking to you, and that is the COMMUNITY, not the
    // software. A rebranded instance introducing itself by our name is the same
    // bug as the sidebar's, one surface further out.
    private val authStore: AuthStore,
) {

    fun post(context: Context, item: NotificationItem) {
        val manager = NotificationManagerCompat.from(context)
        ensureChannel(context)
        // Silently no-ops when the member denied POST_NOTIFICATIONS, which is
        // the right behaviour: they said no, and the in-app list still has
        // everything.
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            // One id per kind, so ten mentions replace each other rather than
            // stacking ten identical lines. The in-app list is the place to see
            // them all; the shade's job is to say "look".
            item.kind.hashCode(),
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(authStore.siteName.value)
                .setContentText(notificationSummary(item))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }

    /** One line for a pile of them. Coming back from a day offline should not be
     *  forty separate buzzes — that is how people turn notifications off. */
    fun postSummary(context: Context, count: Int) {
        val manager = NotificationManagerCompat.from(context)
        ensureChannel(context)
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            SUMMARY_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(authStore.siteName.value)
                .setContentText("$count things happened while you were away")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Notifications", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Mentions, invitations, and anything else addressed to you." },
        )
    }

    private companion object {
        const val CHANNEL_ID = "activity"
        const val SUMMARY_ID = 4202
    }
}
