package com.fabledsword.roundtable.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.fabledsword.roundtable.MainActivity
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.resilience.LaunchGuard
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Keeps the realtime socket open so notifications arrive with the app closed.
 *
 * **Why a socket instead of push.** This APK is installed from the community's
 * own server, not the Play Store, so the policy pressure that pushes every other
 * messaging app onto Firebase does not apply here. The alternatives all cost
 * something worse: UnifiedPush's only embeddable distributor *is* Firebase, and
 * ntfy — good as it is — means asking every member to install and configure a
 * second app.
 *
 * **The socket is not opened here.** [RealtimeClient] connects while anything is
 * collecting one of its flows, so subscribing to `notifications` is the whole
 * mechanism — one connection shared with chat and voice rather than a second one
 * competing with them.
 *
 * **Typed `specialUse`, and that is not arbitrary.** Android 15 stops a
 * `dataSync` foreground service after six hours; Home Assistant lost their
 * persistent connection to exactly that. `shortService` is capped at three
 * minutes. `specialUse` is the only type that may run as long as the user wants
 * it to.
 *
 * The permanent notification in the shade is the honest price of not using
 * Google's push, and the settings screen says so rather than hiding it.
 */
@AndroidEntryPoint
class DeliveryService : Service() {

    // Lazy, so a sticky restart in safe mode builds none of them.
    @Inject lateinit var realtimeLazy: Lazy<RealtimeClient>

    @Inject lateinit var syncLazy: Lazy<NotificationSync>

    @Inject lateinit var authStoreLazy: Lazy<AuthStore>

    @Inject lateinit var conversationsLazy: Lazy<ConversationNotifier>

    private val realtime: RealtimeClient get() = realtimeLazy.get()
    private val sync: NotificationSync get() = syncLazy.get()
    private val authStore: AuthStore get() = authStoreLazy.get()
    private val conversations: ConversationNotifier get() = conversationsLazy.get()

    private var scope: CoroutineScope? = null
    private var job: Job? = null

    @Volatile private var latestStartId = 0

    // True once the stored sign-in and settings have been read.
    @Volatile private var settled = false

    // A failure in a catch-up is logged and the connection carries on; it is
    // not a reason to take the whole app down with it.
    private val logFailures = CoroutineExceptionHandler { _, error ->
        Timber.w(error, "delivery: a background catch-up failed")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForeground comes first, on every start, whatever happens next.
        // A service started with startForegroundService that stops before this
        // call is killed by Android along with the whole app.
        val foreground = goForeground()
        if (!foreground || !mayRun()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        latestStartId = startId
        if (job == null) watch()
        // START_STICKY: if the system reclaims the process, bring it back. The
        // whole point is to be running when nothing else is.
        return START_STICKY
    }

    private fun watch() {
        val serviceScope = CoroutineScope(SupervisorJob() + logFailures)
        scope = serviceScope
        // Collecting is what holds the socket open — see RealtimeClient.
        //
        // Both triggers do the same thing, because they mean the same thing.
        // A frame says "go and look"; coming back from a drop says "go and
        // look at what you missed while you were away". Neither carries the
        // notification itself, so neither can announce the same one twice.
        //
        // Messages travel the same way on their own frame: the conversation
        // list is re-read and the shade made to match it (ConversationNotifier).
        job = serviceScope.launch {
            realtime.notifications.collect { catchUp() }
        }
        serviceScope.launch {
            // Conflated: frames that arrive during a sync collapse into one more
            // sync, so a busy room costs a request per burst, not per message.
            realtime.conversations.conflate().collect { conversations.sync(this@DeliveryService) }
        }
        serviceScope.launch {
            realtime.connected.collect { up ->
                if (up) {
                    catchUp()
                    conversations.sync(this@DeliveryService)
                }
            }
        }
        // The service decides its own end, here, after startForeground has
        // run: signing out or turning delivery off stops it. The stored state
        // is read first, so a restart does not mistake a cookie that has not
        // loaded yet for a sign-out.
        serviceScope.launch {
            authStore.persisted()
            settled = true
            DeliveryLauncher.wanted(authStore).collect { wanted ->
                // The latest start id, so a start that arrived after this
                // decision keeps the service (stopSelf with an older id is a
                // no-op) instead of being stopped before it is served.
                if (!wanted) {
                    // Signed out, or delivery off: nothing will clear these now.
                    conversations.clear(this@DeliveryService)
                    stopSelf(latestStartId)
                }
            }
        }
    }

    /**
     * False in safe mode, which starts nothing and which a
     * sticky restart reaches whatever the launcher decided. False too for a
     * start that arrived after a sign-out the watcher has already acted on;
     * the watcher will not hear of that one again.
     */
    private fun mayRun(): Boolean = !LaunchGuard.safeMode && !(settled && !wantedNow())

    private fun wantedNow(): Boolean =
        authStore.sessionCookie.value != null && authStore.backgroundDelivery.value

    /**
     * Shows the ongoing notice and makes this a foreground service. False when
     * Android refuses, which it can on a sticky restart while the app is in the
     * background; the service then simply ends, and starts on the next launch.
     */
    private fun goForeground(): Boolean = runCatching {
        ensureChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildOngoing(), type)
    }.onFailure { Timber.w(it, "delivery: Android refused the foreground start") }.isSuccess

    private suspend fun catchUp() {
        sync.catchUp(this)
    }

    override fun onDestroy() {
        job = null
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    private fun buildOngoing(): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(if (LaunchGuard.safeMode) "Roundtable" else authStore.siteName.value)
            .setContentText("Watching for notifications")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setOngoing(true)
            .setContentIntent(open)
            // MIN so it sits at the bottom of the shade without a sound or a
            // heads-up. It has to exist; it doesn't have to be loud.
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Background connection", NotificationManager.IMPORTANCE_MIN)
                .apply { description = "The ongoing notice shown while Roundtable watches for notifications." },
        )
    }

    companion object {
        private const val CHANNEL_ID = "delivery"
        private const val NOTIFICATION_ID = 4201

        fun start(context: Context) {
            context.startForegroundService(Intent(context, DeliveryService::class.java))
        }
    }
}
