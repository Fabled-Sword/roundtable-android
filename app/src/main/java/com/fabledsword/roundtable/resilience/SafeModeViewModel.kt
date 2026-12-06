package com.fabledsword.roundtable.resilience

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.models.wire.ClientVersion
import com.fabledsword.roundtable.store.RoundtableDatabase
import com.fabledsword.roundtable.update.InstallLaunch
import com.fabledsword.roundtable.update.InstallOutcome
import com.fabledsword.roundtable.update.InstallOutcomes
import com.fabledsword.roundtable.update.canInstallPackages
import com.fabledsword.roundtable.update.installApk
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Where the update in safe mode has got to. */
sealed interface SafeUpdate {
    data object Idle : SafeUpdate
    data object Checking : SafeUpdate
    data object UpToDate : SafeUpdate
    data class Available(val version: ClientVersion) : SafeUpdate
    data class Downloading(val version: String) : SafeUpdate
    data object Installing : SafeUpdate
    data object NeedsPermission : SafeUpdate
    data class Failed(val reason: String) : SafeUpdate
}

/** Where sending the crash report has got to. */
enum class ReportState { UNSENT, SENDING, SENT, FAILED }

/**
 * Safe mode's state. An AndroidViewModel on the default factory, not Hilt: the
 * dependency graph is one of the things that may be crashing.
 */
class SafeModeViewModel(app: Application) : AndroidViewModel(app) {

    private val updater = SafeUpdater(app)

    val crash: CrashReport? = CrashRecorder.last(app)

    var update by mutableStateOf<SafeUpdate>(SafeUpdate.Idle)
        private set

    var cleared by mutableStateOf(false)
        private set

    var report by mutableStateOf(
        if (crash != null && CrashReporter.alreadySent(app, crash)) ReportState.SENT else ReportState.UNSENT,
    )
        private set

    /** The server's address, for opening it in the browser when the update cannot run here. */
    var server by mutableStateOf<String?>(null)
        private set

    private var downloaded: File? = null

    init {
        viewModelScope.launch {
            server = updater.server()
            check()
        }
        // The install's answer arrives at InstallResultReceiver, which reports
        // to this singleton. Only it is taken from the graph: it has no
        // dependencies, so it cannot be what crashes.
        viewModelScope.launch {
            outcomes(app).outcomes.collect { outcome ->
                update = when (outcome) {
                    InstallOutcome.Installed -> SafeUpdate.Installing
                    InstallOutcome.Declined -> SafeUpdate.Idle
                    is InstallOutcome.Failed -> SafeUpdate.Failed(outcome.reason)
                }
            }
        }
    }

    fun check() {
        update = SafeUpdate.Checking
        viewModelScope.launch {
            update = when (val result = updater.check()) {
                is SafeUpdater.Check.Available -> SafeUpdate.Available(result.version)
                SafeUpdater.Check.UpToDate -> SafeUpdate.UpToDate
                SafeUpdater.Check.NotSignedIn -> SafeUpdate.Failed(NOT_SIGNED_IN)
                is SafeUpdater.Check.Failed -> SafeUpdate.Failed(result.reason)
            }
        }
    }

    fun install(version: ClientVersion) {
        update = SafeUpdate.Downloading(version.version)
        viewModelScope.launch {
            update = runCatching { updater.download(version) }
                .fold(
                    onSuccess = { file ->
                        downloaded = file
                        launchInstall(file)
                    },
                    onFailure = { SafeUpdate.Failed(it.message ?: "The download failed.") },
                )
        }
    }

    fun sendReport() {
        val crash = crash ?: return
        report = ReportState.SENDING
        viewModelScope.launch {
            report = if (CrashReporter.send(getApplication(), crash)) ReportState.SENT else ReportState.FAILED
        }
    }

    /** Back from the "install unknown apps" screen: finish what was started. */
    fun onResume() {
        val file = downloaded
        if (update == SafeUpdate.NeedsPermission && file != null && canInstallPackages(getApplication())) {
            update = launchInstall(file)
        }
    }

    /** Drops the on-device message store and the caches. The sign-in is kept. */
    fun clearCachedData() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val app = getApplication<Application>()
                app.deleteDatabase(RoundtableDatabase.NAME)
                app.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
            cleared = true
        }
    }

    private fun launchInstall(file: File): SafeUpdate =
        when (installApk(getApplication(), file)) {
            InstallLaunch.LAUNCHED -> SafeUpdate.Installing
            InstallLaunch.NEEDS_PERMISSION -> SafeUpdate.NeedsPermission
            InstallLaunch.FAILED -> SafeUpdate.Failed("Android would not start the install.")
        }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SafeModeEntryPoint {
        fun installOutcomes(): InstallOutcomes
    }

    private companion object {
        const val NOT_SIGNED_IN = "This phone isn't signed in, so it can't fetch an update."

        fun outcomes(app: Application): InstallOutcomes =
            EntryPointAccessors.fromApplication(app, SafeModeEntryPoint::class.java).installOutcomes()
    }
}
