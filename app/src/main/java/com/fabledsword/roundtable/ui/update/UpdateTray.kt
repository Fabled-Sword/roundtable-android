package com.fabledsword.roundtable.ui.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.fabledsword.roundtable.BuildConfig
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.update.InstallLaunch
import com.fabledsword.roundtable.update.canInstallPackages
import com.fabledsword.roundtable.update.installApk
import com.fabledsword.roundtable.util.formatBytes

/**
 * How the app tells you about its own update, wherever you are in it.
 *
 * - **Asked on every return to the app,** at most hourly, from the app shell, so
 *   somebody who lives in one channel still hears about it.
 * - **Said in a snackbar,** at most once a day per build until it is installed.
 *   An update is news, not an interruption, so nothing blocks the screen and
 *   dismissing it costs nothing.
 * - **Installed from a sheet holding the same card as Settings,** so the
 *   download, the permission trip and the install exist once.
 *
 * Placed over the whole app by the shell, as the last child of a full-screen
 * Box, so the snackbar sits above every screen's own content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.AutomaticUpdate(viewModel: UpdateViewModel = hiltViewModel()) {
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.checkInBackground() }
    UpdateInstallEffects(viewModel)
    val notices = remember { SnackbarHostState() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        viewModel.news.collect { news ->
            val result = notices.showSnackbar(
                message = if (news.ready) {
                    "Version ${news.version} is downloaded and ready"
                } else {
                    "Version ${news.version} is available"
                },
                actionLabel = if (news.ready) "Install" else "Update",
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) sheetOpen = true
        }
    }
    SnackbarHost(
        hostState = notices,
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding(),
    )
    if (sheetOpen) {
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = rememberModalBottomSheetState(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                UpdateCard(viewModel)
            }
        }
    }
}

/**
 * Hands a downloaded APK to the system installer, and finishes an install the
 * person already agreed to when they come back from granting the permission.
 *
 * Exactly one per [UpdateViewModel]: two would hand the same APK over twice.
 * The shell's model gets it from [AutomaticUpdate]; Settings' from AboutSection.
 */
@Composable
fun UpdateInstallEffects(viewModel: UpdateViewModel) {
    val context = LocalContext.current
    LaunchedEffect(viewModel.apkToInstall) {
        viewModel.apkToInstall?.let { apk ->
            // Which of the three it was decides whether the offer survives. A trip
            // to the permission screen is not an install, and treating it as one
            // would throw away the update the member had just accepted.
            when (installApk(context, apk)) {
                InstallLaunch.LAUNCHED -> viewModel.onInstallCommitted()
                InstallLaunch.NEEDS_PERMISSION -> viewModel.onNeedsInstallPermission()
                InstallLaunch.FAILED -> viewModel.onInstallFailed()
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (viewModel.awaitingPermission && canInstallPackages(context)) {
            viewModel.onInstallPermissionGranted()
        }
    }
}

/**
 * The app's version and its update, as one card: the offered build with its one
 * button, any problem, and an always-present "Check for updates" row. Shown in
 * Settings and in the sheet the snackbar opens, so both are the same surface.
 */
@Composable
fun UpdateCard(viewModel: UpdateViewModel) {
    val info = viewModel.available
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (info != null) {
            val busy = viewModel.downloading || viewModel.installing
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = when {
                        viewModel.downloading -> "Downloading version ${info.version}…"
                        // Fetched over Wi-Fi already, so this costs only a tap.
                        viewModel.ready -> "Version ${info.version} is ready to install"
                        // Not fetched, because the connection is metered: the size
                        // is named so tapping is an informed choice.
                        else -> "Version ${info.version} is available (${formatBytes(info.sizeBytes)})"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                // Committed counts as busy: the button must not offer to do again
                // what the system is already doing.
                Button(onClick = viewModel::downloadAndInstall, enabled = !busy, shape = ButtonShape) {
                    Text(if (viewModel.ready) "Install" else "Download")
                }
            }
        }
        viewModel.error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        CheckForUpdatesRow(viewModel)
    }
}

/**
 * Always there, so a dismissed or missed offer can be asked for again without
 * restarting the app. It also says which version is
 * installed, which is what makes "up to date" believable.
 *
 * A debug build is offered nothing: it carries its own package suffix and the
 * debug key, so the server's APK would install beside it, never over it. The
 * row stays, disabled, so the reason is on screen.
 */
@Composable
private fun CheckForUpdatesRow(viewModel: UpdateViewModel) {
    val canUpdate = !BuildConfig.DEBUG
    // The channel sits BESIDE the version rather than inside it.
    // Blank means the build cannot say (a workstation build), and then nothing
    // is shown rather than a guess.
    val channel = BuildConfig.CHANNEL.takeIf { it.isNotBlank() }
    val versionLine = "Version ${BuildConfig.VERSION_NAME}" + (channel?.let { " · $it" } ?: "")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = canUpdate) { viewModel.check() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Check for updates",
            style = MaterialTheme.typography.bodyLarge,
            color = if (canUpdate) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val status = when {
            !canUpdate -> "A debug build can't update itself"
            viewModel.upToDate -> "You're up to date"
            else -> null
        }
        Text(
            text = listOfNotNull(versionLine, status).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
