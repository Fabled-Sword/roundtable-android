package com.fabledsword.roundtable.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/*
 * The way back in when the password is gone.
 *
 * There was none on this app at all: sign-in offered an address, a secret and
 * the SSO buttons, and nothing else. A member who had forgotten their password
 * had to already know the web app existed and find its URL — which, on a
 * self-hosted instance they may only ever have reached through an invite link,
 * is not a recovery path.
 *
 * **Requesting only, on purpose.** The mail carries an
 * https link into the web app, and this app declares only `roundtable://`
 * schemes, so that link opens a browser. Making it land HERE would need either
 * an App Link — which wants an assetlinks.json on a domain a multi-instance
 * client cannot know at build time — or the server emailing a custom scheme,
 * which would break the same flow for everyone on a desktop. What was broken
 * was having no way to START; that is what this fixes.
 */

/**
 * Ask for a reset link.
 *
 * [initialEmail] is whatever was already typed on the sign-in form, because the
 * address someone just failed to sign in with is nearly always the one they
 * want the link sent to.
 */
@Composable
internal fun PasswordResetDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    viewModel: PasswordResetViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    // Seeded once per opening rather than held across them: a prompt about a
    // forgotten password should not remember the last time you forgot it.
    LaunchedEffect(Unit) { viewModel.open(initialEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.sent) "Check your email" else "Reset password") },
        text = { if (state.sent) SentBody() else RequestBody(state, viewModel::onEmailChange) },
        confirmButton = {
            if (state.sent) {
                TextButton(onClick = onDismiss) { Text("Done") }
            } else {
                TextButton(
                    onClick = viewModel::send,
                    enabled = state.email.isNotBlank() && !state.busy,
                ) {
                    Text(if (state.busy) "Sending…" else "Send link")
                }
            }
        },
        dismissButton = {
            if (!state.sent) TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun RequestBody(state: PasswordResetUiState, onEmailChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "We'll email you a link for setting a new password.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = state.email,
            onValueChange = onEmailChange,
            label = { Text("Email") },
            singleLine = true,
            enabled = !state.busy,
            isError = state.error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentType = ContentType.EmailAddress },
        )
        state.error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * The confirmation, which says less than it looks like it does — and has to.
 *
 * The server answers the same way for an address it has never seen, so that the
 * endpoint cannot be used to ask who is a member here. "Sent" would give that
 * away from the client side instead. Hence *if*.
 */
@Composable
private fun SentBody() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "If that address has an account here, a link is on its way.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = "Open it to set a new password, then come back and sign in.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
