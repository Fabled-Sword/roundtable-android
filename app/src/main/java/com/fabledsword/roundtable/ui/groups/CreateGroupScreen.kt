package com.fabledsword.roundtable.ui.groups

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.Group
import androidx.compose.material3.OutlinedButton
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.SimilarGroup
import com.fabledsword.roundtable.ui.theme.ButtonShape
import com.fabledsword.roundtable.ui.theme.glassCardColors
import com.fabledsword.roundtable.ui.theme.roundtableTopBarColors
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.ui.common.BackButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    onBack: () -> Unit,
    onDone: (String) -> Unit,
    viewModel: CreateGroupViewModel = hiltViewModel(),
) {
    val state = viewModel.state
    Scaffold(
        topBar = {
            TopAppBar(
                colors = roundtableTopBarColors(),
                title = { Text(if (viewModel.isEdit) "Edit group" else "New group") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        val paneModifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state.loading) {
            Box(modifier = paneModifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            CreateGroupForm(
                state = state,
                canSubmit = viewModel.canSubmit,
                submitLabel = if (viewModel.isEdit) "Save changes" else "Create group",
                // A picture needs a space to hang on, so it is offered only
                // while editing one — see onPickAvatar.
                picture = if (viewModel.isEdit) {
                    SpacePicture(viewModel.baseUrl, viewModel::onPickAvatar)
                } else {
                    null
                },
                onName = viewModel::onNameChange,
                onDescription = viewModel::onDescriptionChange,
                onVisibility = viewModel::onVisibilityChange,
                onJoinPolicy = viewModel::onJoinPolicyChange,
                onSubmit = { viewModel.submit(onDone) },
                modifier = paneModifier,
            )
        }
    }
}

/** Spaces that may already cover what's being written, shown while they type.
 *
 *  Deliberately a notice and not a blocker — "is yours different?" is a
 *  question for the person proposing, not a rule the form enforces. Prevention
 *  is the cheaper half: a group never proposed costs nobody a review, and
 *  someone who sees theirs already exists usually joins it instead.
 *
 *  Renders nothing when there's nothing to warn about, so it costs the form no
 *  space until it has something to say.
 */
@Composable
private fun SimilarGroupsNotice(similar: List<SimilarGroup>) {
    if (similar.isEmpty()) return
    OutlinedCard(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "These already exist — is yours different?",
                style = MaterialTheme.typography.labelLarge,
            )
            similar.forEach { group ->
                Text(
                    text = "• ${group.name}${group.description?.let { " — $it" } ?: ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
@Suppress("LongParameterList")
private fun CreateGroupForm(
    state: CreateGroupUiState,
    canSubmit: Boolean,
    submitLabel: String,
    picture: SpacePicture?,
    onName: (String) -> Unit,
    onDescription: (String) -> Unit,
    onVisibility: (String) -> Unit,
    onJoinPolicy: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (state.submittedForReview) {
            ReviewPendingNotice()
            return@Column
        }
        OutlinedTextField(
            value = state.name,
            onValueChange = onName,
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.description,
            onValueChange = onDescription,
            label = { Text("Description") },
            supportingText = {
                Text("What people read to decide whether to join.")
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
        )
        picture?.let { SpacePictureRow(state, it) }
        SimilarGroupsNotice(state.similar)
        // Two questions, not one: "can people find it" and "can they join it"
        // are separate, so "listed, but ask me first" can be said.
        Text("Who can find it", style = MaterialTheme.typography.labelLarge)
        VisibilityPicker(selected = state.visibility, onSelect = onVisibility)
        Text(
            text = visibilityHint(state.visibility),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Who can join", style = MaterialTheme.typography.labelLarge)
        JoinPolicyPicker(selected = state.joinPolicy, onSelect = onJoinPolicy)
        Text(
            text = joinPolicyHint(state.joinPolicy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.error?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Button(shape = ButtonShape, onClick = onSubmit, enabled = canSubmit, modifier = Modifier.fillMaxWidth()) {
            if (state.submitting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Text(submitLabel)
            }
        }
    }
}

/** What the picture row needs to do its job: where media lives, and where to
 *  send the file. A tiny holder rather than two more parameters on a form that
 *  already has eight. */
@Immutable
class SpacePicture(
    val baseUrl: String?,
    val onPick: (Uri) -> Unit,
)

/**
 * The space's picture, on the screen that edits the space.
 *
 * Squared off rather than round, because a circle is this app's shape for a
 * PERSON — the same distinction the room rail draws between a face and a tile.
 */
@Composable
private fun SpacePictureRow(state: CreateGroupUiState, picture: SpacePicture) {
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        uri?.let(picture.onPick)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        val url = mediaUrl(picture.baseUrl, state.avatarPath)
        if (url == null) {
            Box(
                modifier = Modifier
                    .size(PICTURE)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(PICTURE).clip(MaterialTheme.shapes.medium),
            )
        }
        OutlinedButton(
            shape = ButtonShape,
            onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
            enabled = !state.uploading,
        ) {
            Text(
                when {
                    state.uploading -> "Uploading…"
                    state.avatarPath != null -> "Change picture"
                    else -> "Add a picture"
                },
            )
        }
    }
}

private val PICTURE = 64.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisibilityPicker(selected: String, onSelect: (String) -> Unit) {
    val options = listOf("public" to "Public", "private" to "Private")
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = selected == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            ) { Text(label) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JoinPolicyPicker(selected: String, onSelect: (String) -> Unit) {
    val options = listOf(
        Group.JOIN_OPEN to "Anyone",
        Group.JOIN_REQUEST to "By request",
        Group.JOIN_INVITE to "Invite only",
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = selected == value,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
            ) { Text(label) }
        }
    }
}

/** Shown after a space is submitted under an approval policy. Opening it would
 *  be a near-empty page nobody else can see, so explain instead. */
@Composable
private fun ReviewPendingNotice() {
    Text("Sent for review", style = MaterialTheme.typography.titleMedium)
    Text(
        text = "A moderator looks at new groups before they go live — mostly to " +
            "keep the community from splitting across several spaces for the " +
            "same thing. You'll get a notification either way.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun visibilityHint(visibility: String): String =
    if (visibility == "private") {
        "Hidden from the directory — only members and people you invite see it."
    } else {
        "Listed in the directory for everyone."
    }

private fun joinPolicyHint(joinPolicy: String): String = when (joinPolicy) {
    Group.JOIN_REQUEST -> "People ask, and you approve each request."
    Group.JOIN_INVITE -> "Only people you invite — and they still choose to accept."
    else -> "Anyone who can see it joins straight away."
}
