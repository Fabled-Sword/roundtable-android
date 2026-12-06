package com.fabledsword.roundtable.resilience

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.MainActivity
import com.fabledsword.roundtable.RoundtableApplication
import com.fabledsword.roundtable.ui.common.Muted
import com.fabledsword.roundtable.ui.theme.RoundtableTheme

/**
 * Where a crash-looping launch lands instead of the app.
 *
 * A plain activity, not a Hilt entry point, and it starts nothing: no delivery
 * service, no realtime socket, no screen backed by the message store. What it
 * can do is the four things that get somebody out without a computer: read what
 * went wrong, update to a fixed build, try the app again, or clear the data on
 * the phone that the crash might be choking on.
 */
class SafeModeActivity : ComponentActivity() {

    private val safeModel: SafeModeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The built-in palette, not the community's brand colours: those
            // live in the store safe mode does not open.
            RoundtableTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SafeModeScreen(safeModel, onTryAgain = ::tryAgain, onCopy = ::copy, onOpen = ::openUrl)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        safeModel.onResume()
    }

    private fun tryAgain() {
        LaunchGuard.leaveSafeMode(this)
        (application as RoundtableApplication).startNormally()
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText("Roundtable crash", text))
    }

    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    companion object {
        fun open(context: Context) {
            context.startActivity(
                Intent(context, SafeModeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            )
        }
    }
}

@Composable
private fun SafeModeScreen(
    viewModel: SafeModeViewModel,
    onTryAgain: () -> Unit,
    onCopy: (String) -> Unit,
    onOpen: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = "Roundtable didn't start", style = MaterialTheme.typography.headlineSmall)
        Muted("It closed as it opened, more than once. Safe mode starts nothing else.")
        viewModel.crash?.let { CrashCard(it, viewModel.report, viewModel::sendReport, onCopy) }
        UpdateCard(viewModel, onOpen)
        OutlinedButton(onClick = onTryAgain, modifier = Modifier.fillMaxWidth()) {
            Text("Try the app again")
        }
        ClearRow(cleared = viewModel.cleared, onClear = viewModel::clearCachedData)
    }
}

@Composable
private fun CrashCard(crash: CrashReport, report: ReportState, onSend: () -> Unit, onCopy: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "What went wrong", style = MaterialTheme.typography.titleSmall)
            SelectionContainer {
                Text(text = crash.summary, style = MaterialTheme.typography.bodyMedium)
            }
            if (expanded) {
                SelectionContainer {
                    Text(
                        text = crash.detail,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide details" else "Show details")
                }
                TextButton(onClick = { onCopy(crashText(crash)) }) { Text("Copy") }
            }
            ReportRow(report, onSend)
        }
    }
}

@Composable
private fun ReportRow(report: ReportState, onSend: () -> Unit) {
    when (report) {
        ReportState.UNSENT -> Button(onClick = onSend) { Text("Send report") }
        ReportState.SENDING -> Muted("Sending…")
        ReportState.SENT -> Muted("Sent to your server's admin logs.")
        ReportState.FAILED -> TextButton(onClick = onSend) { Text("Couldn't send. Try again") }
    }
}

@Composable
private fun UpdateCard(viewModel: SafeModeViewModel, onOpen: (String) -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = "Update", style = MaterialTheme.typography.titleSmall)
            when (val update = viewModel.update) {
                SafeUpdate.Idle -> Button(onClick = viewModel::check) { Text("Check for an update") }
                SafeUpdate.Checking -> Muted("Checking…")
                SafeUpdate.UpToDate -> {
                    Muted("No newer version yet.")
                    TextButton(onClick = viewModel::check) { Text("Check again") }
                }
                is SafeUpdate.Available -> Button(onClick = { viewModel.install(update.version) }) {
                    Text("Install ${update.version.version}")
                }
                is SafeUpdate.Downloading -> Muted("Downloading ${update.version}…")
                SafeUpdate.Installing -> Muted("Installing. Roundtable restarts when it's done.")
                SafeUpdate.NeedsPermission -> Muted("Allow installs from Roundtable, then come back.")
                is SafeUpdate.Failed -> UpdateFailed(update.reason, viewModel, onOpen)
            }
        }
    }
}

@Composable
private fun UpdateFailed(reason: String, viewModel: SafeModeViewModel, onOpen: (String) -> Unit) {
    Muted(reason)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = viewModel::check) { Text("Try again") }
        viewModel.server?.let { server ->
            TextButton(onClick = { onOpen("$server/settings") }) { Text("Get it in the browser") }
        }
    }
}

@Composable
private fun ClearRow(cleared: Boolean, onClear: () -> Unit) {
    if (cleared) {
        Muted("Saved messages and pictures cleared. You're still signed in.")
    } else {
        TextButton(onClick = onClear) { Text("Clear saved messages and pictures") }
    }
}

private fun crashText(crash: CrashReport): String =
    "Roundtable ${crash.version} · ${crash.kind}\n${crash.summary}\n\n${crash.detail}"
