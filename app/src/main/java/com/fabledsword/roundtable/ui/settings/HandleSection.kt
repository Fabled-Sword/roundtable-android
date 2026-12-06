package com.fabledsword.roundtable.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.HandleRequest
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors

/** Handle-change section of the profile screen. A handle change is request →
 *  admin approval, so this shows either the pending request (with cancel) or the
 *  request form. */
@Composable
internal fun HandleSection(viewModel: AccountViewModel) {
    val state = viewModel.state
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = "Handle", style = MaterialTheme.typography.titleSmall)
            if (viewModel.currentHandle.isNotBlank()) {
                Text(
                    text = "Currently @${viewModel.currentHandle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val pending = state.pendingHandle
            if (pending != null) {
                PendingHandle(pending = pending, onCancel = viewModel::cancelHandle)
            } else {
                HandleForm(
                    state = state,
                    canSubmit = viewModel.canSubmitHandle,
                    onHandle = viewModel::onHandleChange,
                    onNote = viewModel::onNoteChange,
                    onSubmit = viewModel::submitHandle,
                )
            }
        }
    }
}

@Composable
private fun PendingHandle(pending: HandleRequest, onCancel: () -> Unit) {
    Text(
        text = "@${pending.requestedHandle} — awaiting admin approval",
        style = MaterialTheme.typography.bodyMedium,
    )
    pending.note?.takeIf { it.isNotBlank() }?.let { note ->
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onCancel) { Text("Cancel request") }
    }
}

@Composable
private fun HandleForm(
    state: AccountUiState,
    canSubmit: Boolean,
    onHandle: (String) -> Unit,
    onNote: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    OutlinedTextField(
        value = state.handleField,
        onValueChange = onHandle,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("New handle") },
        prefix = { Text("@") },
        singleLine = true,
        isError = state.handleError != null,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Next,
        ),
    )
    OutlinedTextField(
        value = state.noteField,
        onValueChange = onNote,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Reason (optional)") },
        singleLine = true,
    )
    state.handleError?.let { message ->
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    Button(
        shape = ButtonShape,
        onClick = onSubmit,
        enabled = canSubmit,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (state.submittingHandle) "Requesting…" else "Request handle change")
    }
}
