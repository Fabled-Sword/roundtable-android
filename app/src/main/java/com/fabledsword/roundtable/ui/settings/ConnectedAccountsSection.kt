package com.fabledsword.roundtable.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.ui.common.Muted
import com.fabledsword.roundtable.models.wire.LinkedIdentity
import com.fabledsword.roundtable.models.wire.ProviderInfo
import com.fabledsword.roundtable.ui.auth.launchCustomTab
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Connected OIDC identities: list the accounts linked to this login, unlink them
 *  (guarded so the last remaining login method can't be stranded), and connect a
 *  new provider via the native link handoff (Custom Tab → link_code → exchange). */
@Composable
internal fun ConnectedAccountsSection(viewModel: AccountViewModel) {
    val state = viewModel.state
    val context = LocalContext.current
    var confirm by remember { mutableStateOf<LinkedIdentity?>(null) }
    // The link start hands back a Custom Tab URL; open it, then clear the one-shot.
    LaunchedEffect(state.launchLinkUrl) {
        state.launchLinkUrl?.let { url ->
            launchCustomTab(context, url)
            viewModel.onLinkLaunched()
        }
    }
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "Connected accounts", style = MaterialTheme.typography.titleSmall)
            LinksBody(state = state, canUnlink = viewModel.canUnlink, onRemove = { confirm = it })
            ConnectRow(
                providers = viewModel.connectableProviders,
                linking = state.linking,
                onConnect = viewModel::startLink,
            )
        }
    }
    confirm?.let { link ->
        UnlinkConfirmDialog(
            link = link,
            onConfirm = {
                viewModel.unlink(link.provider)
                confirm = null
            },
            onDismiss = { confirm = null },
        )
    }
}

@Composable
private fun LinksBody(state: AccountUiState, canUnlink: Boolean, onRemove: (LinkedIdentity) -> Unit) {
    when {
        state.linksLoading -> CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
        )
        state.links.isNotEmpty() -> state.links.forEach { link ->
            LinkedRow(link = link, canUnlink = canUnlink, onRemove = { onRemove(link) })
        }
        state.linksLoadFailed -> Muted("Couldn't load your connected accounts.")
        else -> Muted("No connected sign-in accounts.")
    }
    if (!canUnlink && state.links.isNotEmpty()) {
        Muted("Set a password before removing your only sign-in method.")
    }
    state.linksError?.let { message ->
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ConnectRow(providers: List<ProviderInfo>, linking: Boolean, onConnect: (String) -> Unit) {
    if (providers.isEmpty()) return
    HorizontalDivider()
    providers.forEach { provider ->
        FilledTonalButton(
            shape = ButtonShape,
            onClick = { onConnect(provider.slug) },
            enabled = !linking,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Connect ${provider.label}")
        }
    }
    if (linking) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Muted("Connecting…")
        }
    }
}

@Composable
private fun LinkedRow(link: LinkedIdentity, canUnlink: Boolean, onRemove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = link.label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = connectedLabel(link.linkedAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRemove, enabled = canUnlink) { Text("Remove") }
    }
}

@Composable
private fun UnlinkConfirmDialog(link: LinkedIdentity, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remove ${link.label}?") },
        text = { Text("You'll no longer be able to sign in with ${link.label}.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Remove") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}


private val CONNECTED_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy")

private fun connectedLabel(iso: String): String {
    val date = runCatching {
        Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
    }.getOrNull() ?: return "Connected"
    return "Connected ${date.format(CONNECTED_FORMAT)}"
}
