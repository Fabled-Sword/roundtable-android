package com.fabledsword.roundtable.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.resilience.LaunchGuard
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * Reconnects after a reboot.
 *
 * Without this, notifications stop arriving until the member next opens the app
 * — which is exactly when they least need telling. `RECEIVE_BOOT_COMPLETED` is
 * one of the few exemptions that may start a foreground service from the
 * background, so this is allowed to do what it does.
 *
 * Reads the persisted preferences directly rather than waiting on
 * [DeliveryLauncher]: a receiver has a few seconds to live and the flow-based
 * launcher may not have observed anything yet.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    // Lazy, so a boot in safe mode builds nothing.
    @Inject lateinit var authStoreLazy: Lazy<AuthStore>

    private val authStore: AuthStore get() = authStoreLazy.get()

    override fun onReceive(context: Context, intent: Intent) {
        // Safe mode starts nothing.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED || LaunchGuard.safeMode) return
        // Blocking is acceptable here and nowhere else: onReceive has no
        // coroutine scope, the read is a single DataStore fetch, and the
        // alternative is a goAsync() dance for one boolean.
        val signedIn = runBlocking { authStore.persisted().sessionCookie != null }
        if (signedIn && authStore.backgroundDelivery.value) DeliveryLauncher.start(context)
    }
}
