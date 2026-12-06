package com.fabledsword.roundtable.voice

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
import androidx.core.app.Person
import androidx.core.app.ServiceCompat
import com.fabledsword.roundtable.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Foreground service (type microphone) that keeps a voice call running while the
 * app is backgrounded — closing the UI never touches the call; only killing the
 * process ends it. Started/stopped by [VoiceServiceLauncher] as the call begins
 * and ends.
 *
 * The notification is the call's out-of-app widget: `CallStyle.forOngoingCall`,
 * so the system renders it as a real call (prominent, with the room's name and
 * its own hang-up), plus a mute toggle. It follows the live state — mute it
 * in-app and the notification says so.
 */
@AndroidEntryPoint
class VoiceCallService : Service() {
    @Inject lateinit var controller: VoiceController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watchJob: Job? = null

    @Volatile private var latestStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_LEAVE -> {
                controller.leave()
                stopSelf()
            }
            // The state watcher re-renders the notification.
            ACTION_TOGGLE_MUTE -> controller.setMuted(!controller.state.value.muted)
            else -> start(startId)
        }
        return START_NOT_STICKY
    }

    /**
     * startForeground first, then the service decides its own end: when the
     * call ends, the watcher stops it. Stopping it from
     * the launcher instead could land before startForeground on a call that
     * ends at once, which Android answers by killing the app.
     */
    private fun start(startId: Int) {
        latestStartId = startId
        if (!goForeground() || !controller.state.value.inCall) stopSelf(startId)
    }

    /** False when Android refuses: no microphone grant, or a start from the background. */
    private fun goForeground(): Boolean = runCatching {
        ensureChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(controller.state.value), type)
        watchState()
    }.onFailure { Timber.w(it, "voice: Android refused the foreground start") }.isSuccess

    /** Keep the notification honest: room name and mute state can change while
     *  the call runs, and a stale "Mute" button is worse than none. */
    private fun watchState() {
        if (watchJob != null) return
        watchJob = scope.launch {
            controller.state
                .map { Triple(it.inCall, it.muted, it.roomName) }
                .distinctUntilChanged()
                .collect { (inCall, _, _) ->
                    if (inCall) {
                        getSystemService(NotificationManager::class.java)
                            ?.notify(NOTIFICATION_ID, buildNotification(controller.state.value))
                    } else {
                        stopSelf(latestStartId)
                    }
                }
        }
    }

    override fun onDestroy() {
        watchJob?.cancel()
        watchJob = null
        super.onDestroy()
    }

    private fun buildNotification(state: VoiceCallState): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val leave = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceCallService::class.java).setAction(ACTION_LEAVE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val toggleMute = PendingIntent.getService(
            this,
            2,
            Intent(this, VoiceCallService::class.java).setAction(ACTION_TOGGLE_MUTE),
            PendingIntent.FLAG_IMMUTABLE,
        )
        // CallStyle needs a Person; the "caller" here is the room itself.
        val room = Person.Builder().setName(state.roomName ?: "Voice call").build()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setStyle(NotificationCompat.CallStyle.forOngoingCall(room, leave))
            .setContentText(if (state.muted) "In call — muted" else "In call")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(
                if (state.muted) android.R.drawable.ic_btn_speak_now else android.R.drawable.ic_lock_silent_mode,
                if (state.muted) "Unmute" else "Mute",
                toggleMute,
            )
            .build()
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Voice calls", NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "voice_call"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_LEAVE = "com.fabledsword.roundtable.voice.LEAVE"
        private const val ACTION_TOGGLE_MUTE = "com.fabledsword.roundtable.voice.TOGGLE_MUTE"

        /**
         * Start (or refresh) the ongoing-call foreground service. It stops
         * itself when the call ends. A refusal is logged, not fatal: the call
         * goes on, without the background microphone.
         */
        fun start(context: Context) {
            runCatching { context.startForegroundService(Intent(context, VoiceCallService::class.java)) }
                .onFailure { Timber.w(it, "voice: could not start the call service") }
        }
    }
}
