package com.fabledsword.roundtable.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabledsword.roundtable.ui.common.LoadingPlaceholder
import com.fabledsword.roundtable.ui.common.PlaceholderLayout
import com.fabledsword.roundtable.ui.theme.ButtonShape

@Composable
fun JoinScreen(
    onJoined: () -> Unit,
    onCancel: () -> Unit,
    viewModel: JoinViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    LaunchedEffect(viewModel.launchUrl) {
        viewModel.launchUrl?.let { url ->
            launchCustomTab(context, url)
            viewModel.onSsoLaunched()
        }
    }
    LaunchedEffect(viewModel.signedIn) {
        if (viewModel.signedIn) onJoined()
    }
    val cancel: () -> Unit = {
        viewModel.cancel()
        onCancel()
    }
    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                viewModel.loading -> LoadingPlaceholder(PlaceholderLayout.DETAIL, contentPadding = 0.dp)
                viewModel.verifyEmailNotice -> VerifyEmailNotice(viewModel.email, cancel)
                !viewModel.inviteValid -> InviteInvalid(cancel)
                else -> JoinContent(viewModel = viewModel, onCancel = cancel)
            }
        }
    }
}

@Composable
private fun JoinContent(
    viewModel: JoinViewModel,
    onCancel: () -> Unit,
) {
    val busy = viewModel.submitting || viewModel.ssoInProgress
    val siteName by viewModel.siteName.collectAsStateWithLifecycle()
    CommunityGreeting(name = siteName, line = "You're invited. Make your account to join.")
    viewModel.note?.let { note ->
        Text(
            "Invited: $note",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (viewModel.providers.isNotEmpty()) {
        viewModel.providers.forEach { provider ->
            ProviderButton(label = provider.label, enabled = !busy, onClick = { viewModel.startSso(provider) })
        }
        OrDivider()
    }
    RegisterForm(viewModel = viewModel, enabled = !busy)
    viewModel.error?.let { message ->
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
    Button(
        shape = ButtonShape,
        onClick = viewModel::submitRegister,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (viewModel.submitting) "Creating account…" else "Create account")
    }
    if (viewModel.ssoInProgress) SsoProgressRow()
    TextButton(onClick = onCancel, enabled = !busy) {
        Text("Already have an account? Sign in")
    }
}

// Same reasoning as LoginScreen's CredentialFields — and NewPassword rather
// than Password, which is what asks a manager to GENERATE one rather than
// offer what it already has.
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun RegisterForm(
    viewModel: JoinViewModel,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = viewModel.displayName,
        onValueChange = viewModel::onDisplayNameChange,
        label = { Text("Your name") },
        singleLine = true,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.PersonFullName },
    )
    OutlinedTextField(
        value = viewModel.email,
        onValueChange = viewModel::onEmailChange,
        label = { Text("Email") },
        singleLine = true,
        enabled = enabled && viewModel.boundEmail == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.EmailAddress },
    )
    OutlinedTextField(
        value = viewModel.password,
        onValueChange = viewModel::onPasswordChange,
        label = { Text("Password") },
        supportingText = { Text("At least 12 characters") },
        singleLine = true,
        enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.NewPassword },
    )
}

@Composable
private fun InviteInvalid(onCancel: () -> Unit) {
    Text("Invite unavailable", style = MaterialTheme.typography.headlineSmall)
    Text(
        "This invite link is invalid, used up, or expired. Ask for a new one, or sign in below.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(shape = ButtonShape, onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
        Text("Go to sign in")
    }
}

@Composable
private fun VerifyEmailNotice(
    email: String,
    onContinue: () -> Unit,
) {
    Text("Almost there", style = MaterialTheme.typography.headlineSmall)
    Text(
        "We sent a verification link to $email. Confirm it, then sign in.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Button(shape = ButtonShape, onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
        Text("Go to sign in")
    }
    // Under the primary action: the link usually arrives, and the answer to
    // "it didn't" should be present without competing with the ordinary path.
    ResendVerificationRow(email = email)
}
