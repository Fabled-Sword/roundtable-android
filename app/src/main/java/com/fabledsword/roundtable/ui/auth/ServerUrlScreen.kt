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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.ui.theme.ButtonShape

@Composable
fun ServerUrlScreen(
    onContinue: () -> Unit,
    viewModel: ServerUrlViewModel = hiltViewModel(),
) {
    Scaffold { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CommunityGreeting(name = "Roundtable", line = "Connect to your community.")
            Text(
                "Enter your community's address. It's always reached over https, so " +
                    "just the domain is enough.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = viewModel.url,
                onValueChange = viewModel::onUrlChange,
                label = { Text("Server URL") },
                placeholder = { Text("your.community") },
                singleLine = true,
                isError = viewModel.error != null,
                supportingText = { viewModel.error?.let { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                shape = ButtonShape,
                onClick = viewModel::submit,
                // Nothing moves on until the address has answered for itself.
                enabled = viewModel.url.isNotBlank() && !viewModel.checking,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (viewModel.checking) "Checking…" else "Continue")
            }
        }
    }
    // The address is stored only once the check passes, so this is the signal
    // that there is somewhere to go.
    LaunchedEffect(viewModel.accepted) {
        if (viewModel.accepted) onContinue()
    }
}
