package com.fabledsword.roundtable.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.DeviceSession
import com.fabledsword.roundtable.ui.common.Muted
import com.fabledsword.roundtable.ui.common.rememberNow
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.util.relativeTime

/** Everywhere this account is signed in, mirroring the web's
 *  SignedInDevices card. This phone has the Sign out row below, so it carries no
 *  button of its own here. */
@Composable
internal fun DevicesSection(viewModel: DevicesViewModel = hiltViewModel()) {
    val state = viewModel.state
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "Signed-in devices", style = MaterialTheme.typography.titleSmall)
            when {
                state.loading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                state.loadFailed -> Muted("Couldn't load your devices.")
                else -> state.sessions.forEach { session ->
                    DeviceRow(session = session, busy = state.busy, onEnd = { viewModel.end(session) })
                }
            }
            state.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (state.others > 0) {
                FilledTonalButton(
                    shape = ButtonShape,
                    onClick = viewModel::endOthers,
                    enabled = state.busy == null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.busy == ALL_OTHERS) "Signing out…" else "Sign out everywhere else")
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(session: DeviceSession, busy: String?, onEnd: () -> Unit) {
    val now = rememberNow()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = session.device, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (session.current) "This device" else activeLabel(relativeTime(session.lastSeenAt, now)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!session.current) {
            TextButton(onClick = onEnd, enabled = busy == null) {
                Text(if (busy == session.id) "Signing out…" else "Sign out")
            }
        }
    }
}

// relativeTime answers "now", "5m", "3d" — or "" when the time won't parse.
private fun activeLabel(age: String): String =
    when (age) {
        "" -> "Signed in"
        "now" -> "Active now"
        else -> "Active $age ago"
    }
