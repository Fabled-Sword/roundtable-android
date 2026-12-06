package com.fabledsword.roundtable.ui.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.update.InstallOutcome
import com.fabledsword.roundtable.update.InstallOutcomes
import com.fabledsword.roundtable.update.UpdateAnswer
import com.fabledsword.roundtable.update.UpdateInfo
import com.fabledsword.roundtable.update.UpdateRepository
import com.fabledsword.roundtable.update.UpdateTold
import com.fabledsword.roundtable.update.dueToAsk
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val repository: UpdateRepository,
    private val installOutcomes: InstallOutcomes,
    private val told: UpdateTold,
) : ViewModel() {

    /** A newer version to offer, or null.
     *
     *  On an unmetered network the news about it is held until the APK is
     *  ALREADY on the device, so what reaches the person is an offer to install,
     *  not an offer to start a download and wait. */
    var available by mutableStateOf<UpdateInfo?>(null)
        private set

    /** A check asked for by hand found nothing newer. Shown on the update card
     *  so pressing "Check for updates" visibly answers. */
    var upToDate by mutableStateOf(false)
        private set

    /** When the last check ran, so coming back to the app twice in a minute is
     *  one check rather than two (see dueToAsk). */
    private var lastCheckAt = 0L

    private val said = Channel<UpdateNews>(Channel.CONFLATED)

    /** Something to say about an update, at most once a day per build. Whoever
     *  hosts the snackbar collects this; nobody else should. */
    val news: Flow<UpdateNews> = said.receiveAsFlow()

    /** True when the update is downloaded and ready to install right now. */
    var ready by mutableStateOf(false)
        private set

    var downloading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** One-shot: a downloaded APK ready to hand to the installer. */
    var apkToInstall by mutableStateOf<File?>(null)
        private set

    /** True once the member has been sent to the "install unknown apps" screen and
     *  the offer is waiting for them to come back. */
    var awaitingPermission by mutableStateOf(false)
        private set

    /** Handed to the system and waiting on its answer. The offer is NOT retired
     *  here: a committed session can still come back declined or failed, and
     *  clearing on commit would lose the offer the same way tapping Install used
     *  to. */
    var installing by mutableStateOf(false)
        private set

    init {
        // What the SYSTEM said about the install, which the old intent-based
        // path could never tell us. A success usually ends with this process
        // being killed by the update, so the interesting cases here are the two
        // that leave the app running.
        viewModelScope.launch {
            installOutcomes.outcomes.collect { outcome ->
                installing = false
                when (outcome) {
                    // Only the SYSTEM saying it went in retires the offer.
                    is InstallOutcome.Installed -> clearOffer()
                    // Not an error. They were asked and said no, so the offer
                    // stays exactly where it was and says nothing about it.
                    is InstallOutcome.Declined -> Unit
                    is InstallOutcome.Failed -> error = outcome.reason
                }
                installOutcomes.clear()
            }
        }
    }

    /**
     * Look for an update and decide how to offer it.
     *
     * Callable again, which is the point: anything that clears the offer —
     * including a tap that merely opened a settings page — must leave a way
     * back to it short of killing the process.
     */
    fun check(announce: Boolean = false) {
        if (downloading) return
        viewModelScope.launch {
            val answer = repository.check()
            upToDate = answer == UpdateAnswer.Current && !announce
            val update = (answer as? UpdateAnswer.Offer)?.info ?: return@launch
            available = update
            // Already fetched on an earlier run: offer it as ready rather than
            // downloading 25MB a second time. On Wi-Fi, fetch it quietly first,
            // because being told about an update AND made to wait for it is two
            // interruptions where one would do. On mobile data, the card asks
            // first and names the size (UpdateRepository.onUnmeteredNetwork).
            // A failed background fetch still offers the update; tapping retries.
            ready = repository.cached(update.version) != null ||
                (repository.onUnmeteredNetwork() && fetchQuietly(update))
            if (announce) tellIfDue()
        }
    }

    private suspend fun fetchQuietly(info: UpdateInfo): Boolean {
        downloading = true
        val fetched = fetch(info)
        downloading = false
        return fetched
    }

    /** Says the offer, if this build has not been mentioned today. */
    private fun tellIfDue() {
        val info = available ?: return
        if (told.sayIfDue(info.version)) said.trySend(UpdateNews(info.version, ready))
    }

    private suspend fun fetch(info: UpdateInfo): Boolean =
        try {
            repository.download(info.version, info.sha256)
            true
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Throwable,
        ) {
            Timber.e(e, "Update download failed")
            false
        }

    /** Install what is already here, or fetch it first if it isn't. */
    fun downloadAndInstall() {
        val info = available ?: return
        if (downloading) return
        viewModelScope.launch {
            error = null
            val existing = repository.cached(info.version)
            if (existing != null) {
                apkToInstall = existing
                return@launch
            }
            downloading = true
            if (fetch(info)) {
                apkToInstall = repository.cached(info.version)
                ready = true
            } else {
                error = "Couldn't download the update. Please try again."
            }
            downloading = false
        }
    }

    /** Handed to the system. Nothing is retired yet — see [installing]. */
    fun onInstallCommitted() {
        apkToInstall = null
        awaitingPermission = false
        installing = true
    }

    private fun clearOffer() {
        apkToInstall = null
        available = null
        awaitingPermission = false
        ready = false
    }

    /**
     * We only opened the permission screen; nothing is installing.
     *
     * The APK is dropped so the effect that hands it over does not re-fire, but
     * the OFFER stays — that is the whole fix. Accepting an update and being
     * shown a settings page is not the same as accepting an update, and the app
     * used to treat them identically.
     */
    fun onNeedsInstallPermission() {
        apkToInstall = null
        awaitingPermission = true
        error = "Allow Roundtable to install apps, then come back — the update will carry on."
    }

    /** Nothing would take the intent. Rare, and not a reason to lose the offer. */
    fun onInstallFailed() {
        apkToInstall = null
        awaitingPermission = false
        installing = false
        error = "This device wouldn't open the installer."
    }

    /** Back from the settings screen with the permission granted — finish what
     *  they already agreed to rather than making them tap Install a second time. */
    fun onInstallPermissionGranted() {
        if (!awaitingPermission) return
        awaitingPermission = false
        error = null
        downloadAndInstall()
    }

    /**
     * The automatic path: look, fetch, and then say something.
     *
     * Called every time the app comes to the front, from the app shell, so being
     * anywhere in the app is enough to hear about an update.
     * The branches are
     * ordered by what is already known:
     * - Busy downloading or installing: nothing to add.
     * - Found but not fetched, which almost always means the last look was on
     *   mobile data: retry the FETCH on Wi-Fi, ignoring the hourly limit, so an
     *   update found on the train arrives once they get home.
     * - Already found: say it again if a day has passed.
     * - Otherwise ask the server, at most once an hour.
     */
    fun checkInBackground() {
        val now = System.currentTimeMillis()
        val info = available
        when {
            downloading || installing -> Unit
            info != null && !ready && repository.onUnmeteredNetwork() -> viewModelScope.launch {
                ready = fetchQuietly(info)
                tellIfDue()
            }
            info != null -> tellIfDue()
            dueToAsk(lastCheckAt, now) -> {
                lastCheckAt = now
                check(announce = true)
            }
        }
    }
}

/** An update worth mentioning: which version, and whether it is already
 *  downloaded (so the action can say Install rather than Update). */
data class UpdateNews(val version: String, val ready: Boolean)
