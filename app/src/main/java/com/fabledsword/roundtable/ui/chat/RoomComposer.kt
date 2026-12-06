package com.fabledsword.roundtable.ui.chat

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.chat.applyMention
import com.fabledsword.roundtable.chat.mentionQuery
import com.fabledsword.roundtable.models.wire.ChatMessage

// Everything below the timeline: the typing caption, the reply/edit banner, and
// the composer itself. Split out of ChatRoomScreen.kt when that file crossed
// detekt's per-file function ceiling.

/** Typing caption, reply/edit banner, and the composer — everything below the
 *  timeline, gathered so the screen composable stays readable. */
@Composable
internal fun RoomBottomBar(
    state: ChatRoomUiState,
    viewModel: ChatRoomViewModel,
    onAskPoll: () -> Unit,
) {
    val (pickImage, pickFile) = rememberAttachPickers(viewModel.composer::attach)
    var actionsOpen by remember { mutableStateOf(false) }
    var field by rememberDraftField(state.draft)
    Column {
        // The seam belongs to the whole input surface, not to the pill. It used
        // to live inside Composer, which put the typing caption and the reply
        // banner ABOVE it — hard against the last message, with no edge of their
        // own, while the line sat halfway down the stack.
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        state.typingLabel?.let { TypingRow(it) }
        ComposerBanner(
            replyingTo = state.replyingTo,
            editing = state.editing != null,
            onCancel = { viewModel.composer.setComposer(ComposerMode.Fresh) },
        )
        // Above the field, below the transcript: the keyboard owns the bottom
        // of the screen, so anywhere else opens the list under a thumb.
        MentionPicker(
            items = state.mentionResults,
            onPick = { item ->
                val (text, caret) = applyMention(field.text, field.selection.start, item.label)
                field = TextFieldValue(text, TextRange(caret))
                viewModel.composer.onDraftChange(text)
                viewModel.composer.rememberMention(item)
            },
        )
        // Between the mention list and the field: what you are about to send,
        // where you can still change your mind about it.
        AttachmentChip(
            attachment = state.attachment,
            onRemove = viewModel.composer::clearAttachment,
        )
        Composer(
            field = field,
            attached = state.attachment != null,
            onFieldChange = { next ->
                field = next
                viewModel.composer.onDraftChange(next.text)
                // Null when the caret isn't in an `@…`, which is what closes the
                // list — including after a pick, because the inserted trailing
                // space ends the token.
                viewModel.composer.searchMentions(mentionQuery(next.text, next.selection.start))
            },
            sending = state.sending,
            editing = state.editing != null,
            error = state.sendError,
            onSend = viewModel.composer::send,
            onEditLast = viewModel.composer::editLastOwn,
            // Attaching or asking mid-edit would abandon the edit, so the drawer
            // is offered only from a fresh composer.
            onOpenActions = { actionsOpen = true }.takeIf { state.editing == null },
        )
    }
    if (actionsOpen) {
        AttachSheet(
            onDismiss = { actionsOpen = false },
            onPickImage = pickImage,
            onPickFile = pickFile,
            onAskPoll = onAskPoll,
            onEmoji = { viewModel.composer.onDraftChange(state.draft + it) },
        )
    }
}

/**
 * The two system pickers, as a pair of "open it" lambdas.
 *
 * Launchers must be registered unconditionally and before use, so they cannot
 * live inside the sheet that opens them — they belong to the bar that outlives
 * it. Gathered here so the reasoning below travels with them rather than
 * sitting in the middle of a layout.
 *
 * The photo picker needs no storage permission and shows the app only the one
 * image chosen. The file picker is OpenDocument rather than GetContent because
 * it returns a URI the provider will still name (DISPLAY_NAME), and that name
 * is what the server checks a file's extension against. It asks for
 * [ANY_MIME] rather than a narrower filter because what an instance accepts
 * is the operator's list, not ours: filtering here would disagree with it the
 * moment they changed it, and the server refuses anyway with the wording that
 * actually applied.
 */
@Composable
private fun rememberAttachPickers(onPick: (Uri, Boolean) -> Unit): Pair<() -> Unit, () -> Unit> {
    val image = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        uri?.let { onPick(it, false) }
    }
    val file = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let { onPick(it, true) }
    }
    return Pair(
        { image.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
        { file.launch(arrayOf(ANY_MIME)) },
    )
}

/**
 * The composer's own view of the draft, as a [TextFieldValue].
 *
 * A TextFieldValue rather than a String because the mention picker has to know
 * where the CARET is to tell which `@…` is being typed, and a String-valued
 * TextField never reports that.
 *
 * The view model keeps owning the draft; this resyncs whenever it changes
 * underneath — a draft restored on open, an edit preloading its text, a send
 * clearing it — while leaving the caret alone the rest of the time, which is
 * what stops the cursor jumping to the end on every keystroke.
 */
@Composable
internal fun rememberDraftField(draft: String): MutableState<TextFieldValue> {
    val field = remember { mutableStateOf(TextFieldValue(draft)) }
    LaunchedEffect(draft) {
        if (draft != field.value.text) {
            field.value = TextFieldValue(draft, TextRange(draft.length))
        }
    }
    return field
}

@Composable
internal fun Composer(
    field: TextFieldValue,
    attached: Boolean,
    onFieldChange: (TextFieldValue) -> Unit,
    sending: Boolean,
    editing: Boolean,
    error: String?,
    onSend: () -> Unit,
    onEditLast: () -> Unit,
    onOpenActions: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // The hairline that anchored this to the transcript now heads the whole
        // bottom bar (RoomBottomBar) — structure from a Pewter border rather
        // than a shadow, design system: flat by default.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (error != null) {
                Text(text = error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            // Above the field, so it sits between the text and the keyboard —
            // the shortest distance from selecting a phrase to marking it.
            FormattingRow(field = field, onFieldChange = onFieldChange)
            ComposerInputRow(
                field = field,
                attached = attached,
                onFieldChange = onFieldChange,
                sending = sending,
                editing = editing,
                onSend = onSend,
                onEditLast = onEditLast,
                onOpenActions = onOpenActions,
            )
        }
    }
}

@Composable
private fun ComposerInputRow(
    field: TextFieldValue,
    attached: Boolean,
    onFieldChange: (TextFieldValue) -> Unit,
    sending: Boolean,
    editing: Boolean,
    onSend: () -> Unit,
    onEditLast: () -> Unit,
    onOpenActions: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.animateContentSize(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextField(
            value = field,
            onValueChange = onFieldChange,
            // ↑ with nothing typed rewrites your last message, as it does on the
            // web. Only a hardware keyboard can send it, so this is for a tablet
            // or a dock — a thumb reaches the same edit through the actions
            // sheet. Guarded on an EMPTY field: with text in it, ↑ is how you get
            // to the line above, and stealing that would be a worse trade than
            // the shortcut is worth.
            modifier = Modifier
                .weight(1f)
                .onPreviewKeyEvent { event ->
                    val wantsEdit = event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionUp &&
                        !editing &&
                        field.text.isEmpty()
                    if (wantsEdit) onEditLast()
                    wantsEdit
                },
            placeholder = { Text(if (editing) "Edit message" else "Message") },
            // Inside the pill, not beside it: as a sibling it took width off the
            // field even when idle, which is the whole complaint. In here the
            // field owns the row and the drawer stays one tap away — including
            // mid-sentence, which is when attaching is most likely.
            leadingIcon = onOpenActions?.let { open ->
                {
                    IconButton(onClick = open) {
                        Icon(Icons.Outlined.Add, contentDescription = "Attach, poll, or emoji")
                    }
                }
            },
            maxLines = 5,
            shape = MaterialTheme.shapes.medium,
            // Filled container + no underline indicator (Material's default line
            // reads as unfinished on a chat composer). Rounded like the web's
            // inputs rather than a pill, a touch softer because it grows to
            // several lines.
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
        )
        // Send earns its place only when there is something to send, so an idle
        // composer hands the field another 48dp instead of showing a dead button.
        // An attachment counts as something to send: a picture with no words is
        // the commonest thing anyone sends, and requiring a caption to enable
        // the button would be a worse trap than the one this replaced.
        AnimatedVisibility(visible = field.text.isNotBlank() || attached) {
            FilledIconButton(
                onClick = onSend,
                enabled = !sending,
                modifier = Modifier.size(48.dp),
            ) {
                if (editing) {
                    Icon(Icons.Outlined.Check, contentDescription = "Save")
                } else {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                }
            }
        }
    }
}

/**
 * What is about to be sent with this message, and the way to take it back.
 *
 * The reason picking does not send. A mistouch on + costs one tap
 * to undo instead of a deleted message in a room other people were reading, so
 * the remove control is the load-bearing part of this composable — it is sized
 * for a thumb and labelled for a screen reader rather than being a decorative x.
 *
 * A picture shows itself; a file shows its name, because that is all a file has
 * to show before it has been sent.
 */
@Composable
private fun AttachmentChip(attachment: DraftAttachment?, onRemove: () -> Unit) {
    if (attachment == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (attachment.isFile) {
            Icon(
                Icons.Outlined.AttachFile,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            AsyncImage(
                model = attachment.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small),
            )
        }
        Text(
            text = attachment.name ?: "Picture",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onRemove) {
            Icon(Icons.Outlined.Close, contentDescription = "Remove attachment")
        }
    }
}

/** A banner above the composer when replying to or editing a message, with a cancel. */
@Composable
internal fun ComposerBanner(replyingTo: ChatMessage?, editing: Boolean, onCancel: () -> Unit) {
    val label = when {
        editing -> "Editing message"
        replyingTo != null -> "Replying to ${replyingTo.author?.displayName ?: "message"}"
        else -> null
    } ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onCancel) { Text("Cancel") }
    }
}

@Composable
private fun TypingRow(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

// Whatever the operator's allowlist says; see the picker above.
private const val ANY_MIME = "*/*"
