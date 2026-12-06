package com.fabledsword.roundtable.ui.promote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.TagSuggestion
import com.fabledsword.roundtable.promotions.applyTagSuggestion
import com.fabledsword.roundtable.ui.common.BackButton
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors

/**
 * Making a post of a conversation: pick its messages, title it, label it.
 *
 * The conversation around the tapped message comes ticked, so the usual case
 * is a title and Promote. The messages come first, above the title: what is
 * promoted is usually more than what was tapped, and every message can be
 * ticked or unticked, including the channel's messages on either side.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PromoteScreen(
    onBack: () -> Unit,
    onPromoted: () -> Unit,
    viewModel: PromoteViewModel = hiltViewModel(),
    tags: TagSuggestViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text("Promote conversation") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        val pane = Modifier
            .fillMaxSize()
            .padding(padding)
        val loadError = state.loadError
        when {
            state.loading -> Box(pane, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            loadError != null -> LoadError(loadError, viewModel::load, pane)
            else -> PromoteForm(
                state = state,
                suggestions = tags.suggestions,
                onTitle = viewModel::onTitleChange,
                onTags = { raw ->
                    viewModel.onTagsChange(raw)
                    tags.onFieldChange(raw)
                },
                // Accepting one rewrites the whole field — the fragment being
                // typed is a partial spelling of what was just chosen, so it is
                // replaced rather than added to. See promotions/TagInput.kt.
                onPickTag = { label ->
                    viewModel.onTagsChange(applyTagSuggestion(state.tagsRaw, label))
                    tags.clear()
                },
                onAnnouncement = viewModel::onAnnouncementChange,
                onToggleMessage = viewModel::toggleMessage,
                onSubmit = {
                    tags.clear()
                    viewModel.submit(onPromoted)
                },
                modifier = pane,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun PromoteForm(
    state: PromoteUiState,
    suggestions: List<TagSuggestion>,
    onTitle: (String) -> Unit,
    onTags: (String) -> Unit,
    onPickTag: (String) -> Unit,
    onAnnouncement: (Boolean) -> Unit,
    onToggleMessage: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        state.suggestion?.let { MessagePicker(it, state.chosen, onToggleMessage) }
        OutlinedTextField(
            value = state.title,
            onValueChange = onTitle,
            label = { Text("Title") },
            placeholder = { Text("What was this about?") },
            singleLine = true,
            supportingText = {
                Text("People skim titles in the stream — say what happened, not \"chat\".")
            },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.tagsRaw,
            onValueChange = onTags,
            label = { Text("Labels (optional)") },
            placeholder = { Text("music, plans") },
            singleLine = true,
            supportingText = { Text("Comma separated. Pick an existing label where one fits.") },
            modifier = Modifier.fillMaxWidth(),
        )
        // Directly under the field, so the answer to what you are typing is
        // where you are already looking.
        TagSuggestions(suggestions = suggestions, onPick = onPickTag)
        if (state.canAnnounce) {
            AnnouncementToggle(state.isAnnouncement, onAnnouncement)
        }
        state.submitError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            shape = ButtonShape,
            onClick = onSubmit,
            enabled = state.canSubmit,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (state.submitting) "Promoting…" else "Promote")
        }
    }
}

@Composable
private fun AnnouncementToggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        // Toggle on the whole row, not just the switch: the explanation beneath
        // the label is the part that matters, and it becomes the control's
        // accessible name this way rather than sitting beside an unlabelled one.
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Announce to everyone", style = MaterialTheme.typography.bodyLarge)
            Text(
                // Says plainly what it overrides — this is the one thing that
                // reaches people who muted the group's feed.
                text = "Reaches the whole community, past membership and mute.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun LoadError(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
            Button(shape = ButtonShape, onClick = onRetry) { Text("Retry") }
        }
    }
}
