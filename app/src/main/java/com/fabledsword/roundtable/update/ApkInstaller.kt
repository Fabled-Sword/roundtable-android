package com.fabledsword.roundtable.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import timber.log.Timber
import java.io.File

/**
 * Hands a downloaded APK to the system through a **PackageInstaller session**.
 *
 * Not the legacy `ACTION_VIEW` + `application/vnd.android.package-archive`
 * intent, which has two faults:
 *
 * 1. **It never says we are updating ourselves.** A sideloaded app declaring
 *    `REQUEST_INSTALL_PACKAGES` and flinging a package-archive intent is the
 *    exact signature on-device install heuristics are tuned against, which is
 *    where the "bypassing Android security" warning comes from.
 * 2. **It reports nothing.** `startActivity` and then silence: a refusal, a
 *    cancellation and a success are indistinguishable. The app cannot say what
 *    happened because it was never told.
 *
 * A session fixes both. It streams the APK in, commits with an `IntentSender`,
 * and the system answers on [InstallResultReceiver] — which is what turns
 * "nothing happened" into something the member can read.
 *
 * On API 31+ the update also asks for `USER_ACTION_NOT_REQUIRED`, which the OS
 * grants only for an app updating ITSELF with the same signing key. When it is
 * granted the confirmation dialog disappears entirely; when it is not, the
 * system says `STATUS_PENDING_USER_ACTION` and we show the dialog after all.
 * Either way it is the OS deciding, from facts it can check.
 *
 * The "install unknown apps" grant is still required and still checked first.
 */
fun installApk(
    context: Context,
    apk: File,
): InstallLaunch {
    if (!context.packageManager.canRequestPackageInstalls()) {
        val grant =
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(grant)
            InstallLaunch.NEEDS_PERMISSION
        } catch (e: ActivityNotFoundException) {
            Timber.e(e, "No activity would open the install-permission screen")
            InstallLaunch.FAILED
        }
    }
    return try {
        commitSession(context, apk)
        InstallLaunch.LAUNCHED
    } catch (
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        // A session can fail on I/O, on a full disk, or because the installer
        // refused to open one at all. None of those should take the app down —
        // and the offer survives, so it can be tried again.
        Timber.e(e, "Could not open an install session")
        InstallLaunch.FAILED
    }
}

/** Stream [apk] into a fresh session and commit it. */
private fun commitSession(context: Context, apk: File) {
    val installer = context.packageManager.packageInstaller
    val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Asked for, never assumed: the OS grants it only for a same-signature
        // self-update, and says PENDING_USER_ACTION when it will not.
        params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
    }
    val sessionId = installer.createSession(params)
    installer.openSession(sessionId).use { session ->
        apk.inputStream().use { source ->
            // The session names the stream; the size lets the installer verify it
            // got everything rather than committing a truncated package.
            session.openWrite(APK_STREAM, 0, apk.length()).use { sink ->
                source.copyTo(sink)
                session.fsync(sink)
            }
        }
        session.commit(resultSender(context, sessionId))
    }
}

/** Where the system reports back to. Mutable + one-shot per session id, so two
 *  installs in a row cannot be handed each other's answer. */
private fun resultSender(context: Context, sessionId: Int) =
    PendingIntent.getBroadcast(
        context,
        sessionId,
        Intent(InstallResultReceiver.ACTION).setPackage(context.packageName),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    ).intentSender

/** Whether the member has since allowed this app to install packages — asked on
 *  return from the settings screen, so an accepted offer can finish itself. */
fun canInstallPackages(context: Context): Boolean =
    context.packageManager.canRequestPackageInstalls()

private const val APK_STREAM = "roundtable.apk"
