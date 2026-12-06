package com.fabledsword.roundtable.notifications

import android.content.Context
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Starts [DeliveryService] whenever it should be running: signed in, and the
 * member hasn't turned background delivery off.
 *
 * Mirrors [com.fabledsword.roundtable.voice.VoiceServiceLauncher] — activated by
 * being injected at app startup.
 *
 * **It only ever starts the service; the service stops itself**. Stopping
 * from out here crash-looped the app on Android 12+, two ways. Sending a stop
 * intent with `startService` is refused outright while the app is in the
 * background. And stopping a service that was started with
 * `startForegroundService` before it has called `startForeground` is, to
 * Android, a broken promise: it kills the process. Both happened at every cold
 * start, because the stored cookie is read asynchronously and the first value
 * this flow saw was a not-yet-loaded null, read as "signed out". So it now waits
 * for the stored state before deciding anything, and the decision to stop is
 * made inside the service, after `startForeground` (see [DeliveryService]).
 */
@Singleton
class DeliveryLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authStore: AuthStore,
    @ApplicationScope scope: CoroutineScope,
) {
    init {
        scope.launch {
            authStore.persisted()
            wanted(authStore).filter { it }.collect { start(context) }
        }
    }

    companion object {
        /** Whether background delivery should be running. Read [AuthStore.persisted] first. */
        fun wanted(authStore: AuthStore): Flow<Boolean> =
            combine(authStore.sessionCookie, authStore.backgroundDelivery) { cookie, enabled ->
                cookie != null && enabled
            }.distinctUntilChanged()

        /**
         * Starts the service, or logs why it could not. Android refuses a
         * foreground-service start from the background in most cases, and that
         * refusal is not worth the process: it starts on the next launch instead.
         */
        fun start(context: Context) {
            runCatching { DeliveryService.start(context) }
                .onFailure { Timber.w(it, "delivery: could not start the background connection") }
        }
    }
}
