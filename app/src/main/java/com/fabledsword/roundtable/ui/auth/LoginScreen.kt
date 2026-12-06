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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.fabledsword.roundtable.ui.theme.ButtonShape

@Composable
fun LoginScreen(
    onSignedIn: (suspended: Boolean) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    LaunchedEffect(viewModel.launchUrl) {
        viewModel.launchUrl?.let { url ->
            launchCustomTab(context, url)
            viewModel.onSsoLaunched()
        }
    }
    LaunchedEffect(viewModel.signedIn) {
        if (viewModel.signedIn) onSignedIn(viewModel.signedInSuspended)
    }
    // Screen state: a prompt you opened by mistake should be gone when you come
    // back, and LoginViewModel is about getting in with a credential you have.
    var forgot by remember { mutableStateOf(false) }

    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LoginBody(viewModel) { forgot = true }
        }
    }
    if (forgot) {
        PasswordResetDialog(initialEmail = viewModel.email, onDismiss = { forgot = false })
    }
}

@Composable
private fun LoginBody(viewModel: LoginViewModel, onForgot: () -> Unit) {
    val busy = viewModel.submitting || viewModel.ssoInProgress
    val siteName by viewModel.siteName.collectAsStateWithLifecycle()
    CommunityGreeting(name = siteName, line = "Sign in to join the conversation.")
    if (viewModel.providers.isNotEmpty()) {
        viewModel.providers.forEach { provider ->
            ProviderButton(
                label = provider.label,
                enabled = !busy,
                onClick = { viewModel.startSso(provider) },
            )
        }
        OrDivider()
    }
    CredentialFields(viewModel = viewModel, enabled = !busy)
    viewModel.error?.let { message ->
        Text(
            message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    // The one refusal that can be acted on from this screen. Anything else here
    // is a wrong password or an unreachable server, neither of which we can fix.
    if (viewModel.unverified) ResendVerificationRow(email = viewModel.email)
    Button(
        shape = ButtonShape,
        onClick = viewModel::submit,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (viewModel.submitting) "Signing in…" else "Sign in")
    }
    // Under the button, not beside the password field: it is the thing you reach
    // for after trying, and it should not compete with the attempt itself.
    TextButton(onClick = onForgot, enabled = !busy) {
        Text("Forgot your password?")
    }
    if (viewModel.ssoInProgress) SsoProgressRow()
}

/**
 * The identifier and the secret, each told to the OS what it is.
 *
 * Without a content type a password manager has to guess a field's job from its
 * label and keyboard, which mostly works for FILLING and works badly for
 * SAVING — and saving is the case that matters: a member whose manager doesn't
 * offer to keep a strong unique password will invent a weak one they can retype.
 * The web forms have carried autocomplete attributes
 * from the start; this is the app catching up.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CredentialFields(
    viewModel: LoginViewModel,
    enabled: Boolean,
) {
    OutlinedTextField(
        value = viewModel.email,
        onValueChange = viewModel::onEmailChange,
        label = { Text("Email") },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.EmailAddress },
    )
    OutlinedTextField(
        value = viewModel.password,
        onValueChange = viewModel::onPasswordChange,
        label = { Text("Password") },
        singleLine = true,
        enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.Password },
    )
}
