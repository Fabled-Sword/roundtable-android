package com.fabledsword.roundtable.ui.invites

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.shell.HeaderActions
import com.fabledsword.roundtable.ui.shell.RoundtableTopBar
import com.fabledsword.roundtable.models.wire.Invite
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors

/** Invite management: create a shareable link (optionally emailed + bounded by
 *  uses / expiry), list your invites with their status, share, and revoke. Gated
 *  on admin or the members-can-invite setting (see [InvitesViewModel]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvitesScreen(
    header: HeaderActions,
    viewModel: InvitesViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    val context = LocalContext.current
    Scaffold(
        topBar = {
            // A drawer destination — see the note in RulesScreen. This one has
            // no other way in at all, so its back arrow pointed nowhere in
            // particular.
            RoundtableTopBar(title = "Invite friends", actions = header)
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !state.checked -> CircularProgressIndicator()
                !state.canInvite -> EmptyMessage("Inviting isn't enabled for members right now.")
                else -> InvitesContent(
                    state = state,
                    draft = viewModel.draft,
                    onChange = viewModel::updateDraft,
                    onCreate = viewModel::create,
                    onShare = { url -> shareInvite(context, url) },
                    onRevoke = viewModel::revoke,
                )
            }
        }
    }
}

@Composable
private fun InvitesContent(
    state: InvitesUiState,
    draft: InviteDraft,
    onChange: ((InviteDraft) -> InviteDraft) -> Unit,
    onCreate: () -> Unit,
    onShare: (String) -> Unit,
    onRevoke: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CreateInviteForm(draft = draft, creating = state.creating, onChange = onChange, onCreate = onCreate)
        }
        state.error?.let { message ->
            item { Text(text = message, color = MaterialTheme.colorScheme.error) }
        }
        item { Text(text = "Your invites", style = MaterialTheme.typography.titleSmall) }
        if (state.invites.isEmpty() && !state.loading) {
            item { EmptyMessage("No invites yet — create one above.") }
        }
        items(state.invites, key = { it.id }) { invite ->
            InviteRow(
                invite = invite,
                onShare = { onShare(invite.url) },
                onRevoke = { onRevoke(invite.id) },
            )
        }
    }
}

@Composable
private fun CreateInviteForm(
    draft: InviteDraft,
    creating: Boolean,
    onChange: ((InviteDraft) -> InviteDraft) -> Unit,
    onCreate: () -> Unit,
) {
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "Create an invite", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = draft.email,
                onValueChange = { v -> onChange { it.copy(email = v) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Email (optional — emails the link)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            OutlinedTextField(
                value = draft.note,
                onValueChange = { v -> onChange { it.copy(note = v) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Note (optional)") },
                singleLine = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // What a blank field means, said under it — the server's
                // defaults (invites/routes.py): one use, and no expiry.
                NumberField(
                    value = draft.maxUses,
                    label = "Max uses",
                    hint = "Blank: 1",
                    modifier = Modifier.weight(1f),
                ) { v -> onChange { it.copy(maxUses = v) } }
                NumberField(
                    value = draft.expiresInDays,
                    label = "Expires (days)",
                    hint = "Blank: never",
                    modifier = Modifier.weight(1f),
                ) { v -> onChange { it.copy(expiresInDays = v) } }
            }
            Button(shape = ButtonShape, onClick = onCreate, enabled = !creating, modifier = Modifier.fillMaxWidth()) {
                Text(if (creating) "Creating…" else "Create invite")
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    label: String,
    hint: String,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onChange(raw.filter(Char::isDigit)) },
        modifier = modifier,
        label = { Text(label) },
        supportingText = { Text(hint) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun InviteRow(invite: Invite, onShare: () -> Unit, onRevoke: () -> Unit) {
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = inviteLabel(invite),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = invite.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(invite.status),
                )
            }
            Text(
                text = invite.url,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = usageLabel(invite),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (invite.status == "active") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onShare) { Text("Share") }
                    TextButton(onClick = onRevoke) { Text("Revoke") }
                }
            }
        }
    }
}

@Composable
private fun statusColor(status: String) = when (status) {
    "active" -> MaterialTheme.colorScheme.primary
    "revoked" -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun EmptyMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
    )
}

private fun inviteLabel(invite: Invite): String =
    invite.note?.takeIf { it.isNotBlank() }
        ?: invite.email?.takeIf { it.isNotBlank() }
        ?: "Invite link"

private fun usageLabel(invite: Invite): String {
    val base = "${invite.uses} / ${invite.maxUses} used"
    return invite.createdByName?.let { "$base · by $it" } ?: base
}

private fun shareInvite(context: Context, url: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(send, "Share invite"))
}
