package com.fabledsword.roundtable.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

/**
 * What the system says about an install we committed.
 *
 * This is the half the legacy `ACTION_VIEW` path could not have. There, the app
 * fired an intent and learned nothing — so "it failed", "you cancelled" and "it
 * worked" were the same silence, and a member saw nothing happen.
 *
 * Two of the three statuses need an action rather than a message:
 *
 * * `PENDING_USER_ACTION` — the OS wants a confirmation, so it hands us an
 *   intent to show. This is the ordinary path on a first install, and on any
 *   update where the OS declines to skip the dialog.
 * * `FAILURE_ABORTED` — the member said no. An answer, not an error, and it must
 *   not be dressed up as one.
 */
@AndroidEntryPoint
class InstallResultReceiver : BroadcastReceiver() {

    @Inject lateinit var outcomes: InstallOutcomes

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> confirm(context, intent)
            PackageInstaller.STATUS_SUCCESS -> outcomes.report(InstallOutcome.Installed)
            PackageInstaller.STATUS_FAILURE_ABORTED -> outcomes.report(InstallOutcome.Declined)
            else -> {
                val said = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Timber.w("Install failed: status=%d message=%s", status, said)
                outcomes.report(InstallOutcome.Failed(said ?: "The system refused the update."))
            }
        }
    }

    /** Show the confirmation the OS asked for. NEW_TASK because a receiver has
     *  no activity of its own to start it from. */
    private fun confirm(context: Context, intent: Intent) {
        // Through IntentCompat rather than the bare getParcelableExtra, which is
        // deprecated from API 33 and typed loosely enough to hand back anything.
        val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
        if (confirm == null) {
            outcomes.report(InstallOutcome.Failed("The system asked for a confirmation it did not supply."))
            return
        }
        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(confirm) }
            .onFailure {
                Timber.e(it, "Could not show the install confirmation")
                outcomes.report(InstallOutcome.Failed("Couldn't open the installer."))
            }
    }

    companion object {
        /** Our own action, package-scoped on the sending side, so nothing else
         *  can feed this receiver an install result. */
        const val ACTION = "com.fabledsword.roundtable.INSTALL_RESULT"
    }
}
