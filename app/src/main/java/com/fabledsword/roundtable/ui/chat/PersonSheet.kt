package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.ui.common.ReportDialog
import com.fabledsword.roundtable.util.mediaUrl

/*
 * What you can do about a PERSON, opened from their face — in the transcript,
 * and from the roster of a voice call.
 *
 * The transcript is where members spend nearly all their time, so it has to be
 * a route to a person, not only the feed, search and member lists.
 *
 * That matters more than a link because of how notifications work here: a chat
 * reply is a QUOTE, a reference to what somebody said rather than an address
 * to them, so it deliberately notifies nobody. A DM is how you reach a person,
 * and this sheet is the quickest way to start one.
 *
 * Deliberately NOT a moderation sheet. Suspending stays
 * on the profile, where it takes intent to arrive; a mis-tap here would carry
 * consequences. What it carries instead is the member's own recourse — report,
 * and take back a report you filed.
 */

/**
 * Draw the sheet, and hand back the way to open it.
 *
 * The state has to live above [rememberMessageActions] — the action bundle
 * captures the opener — but ChatRoomScreen is at detekt's sixty-line ceiling and
 * has no room for five more lines of plumbing. So the sheet keeps its own state
 * here and the screen holds one line.
 *
 * Opened on a PERSON, with the message they are being opened FROM when there is
 * one. A voice call's roster is a place you see somebody's face and had no route
 * to them, and it has no message in hand — so reporting simply is not offered
 * there, which is the same rule the transcript already follows: you report a
 * thing that was said, not a person.
 */
@Composable
internal fun rememberPersonSheet(
    baseUrl: String?,
    selfId: String?,
    nav: PersonNav,
): (person: Author, messageId: String?) -> Unit {
    // Screen state, not model state: a sheet about a person should close when
    // you leave the room, and it has nothing to say to the timeline.
    var personFor by remember { mutableStateOf<Author?>(null) }
    var messageFor by remember { mutableStateOf<String?>(null) }
    PersonSheetHost(
        person = personFor,
        messageId = messageFor,
        isSelf = personFor != null && personFor?.id == selfId,
        baseUrl = baseUrl,
        nav = nav,
        onDismiss = { personFor = null },
    )
    return { person, messageId ->
        personFor = person
        messageFor = messageId
    }
}

@Composable
@Suppress("LongParameterList")
private fun PersonSheetHost(
    person: Author?,
    messageId: String?,
    isSelf: Boolean,
    baseUrl: String?,
    nav: PersonNav,
    onDismiss: () -> Unit,
    viewModel: PersonViewModel = hiltViewModel(),
) {
    val author = person ?: return
    var reporting by remember(author.id, messageId) { mutableStateOf(false) }
    LaunchedEffect(author.id, messageId) { viewModel.open(messageId) }
    // Sibling, not nested: a dialog over a bottom sheet leaves two scrims and a
    // drag handle behind the thing being read. Reaching for Report CLOSES the
    // sheet and puts the dialog in its place — the same rule MessageSheets uses.
    if (reporting && messageId != null) {
        ReportDialog(
            onSubmit = { category, note ->
                viewModel.report(messageId, category, note, onFiled = onDismiss)
            },
            onDismiss = onDismiss,
        )
        return
    }
    PersonSheet(
        author = author,
        isSelf = isSelf,
        baseUrl = baseUrl,
        nav = nav,
        onReport = { reporting = true },
        onDismiss = onDismiss,
        viewModel = viewModel,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
private fun PersonSheet(
    author: Author,
    isSelf: Boolean,
    baseUrl: String?,
    nav: PersonNav,
    onReport: () -> Unit,
    onDismiss: () -> Unit,
    viewModel: PersonViewModel,
) {
    val state = viewModel.state
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            PersonHeader(author, baseUrl)
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            // "Message yourself" is not a thing worth offering, so your own face
            // opens a sheet that only goes to your profile.
            if (!isSelf) {
                MessageSheetAction(if (state.busy) "Opening…" else "Message") {
                    viewModel.message(author.id) { roomId ->
                        onDismiss()
                        nav.onOpenRoom(roomId, author.displayName)
                    }
                }
            }
            // A handle is how a profile is addressed. A roster entry whose handle
            // has not landed yet would route to nowhere, so it offers no row
            // rather than a broken one.
            if (author.handle.isNotBlank()) {
                MessageSheetAction(if (isSelf) "Your profile" else "View profile") {
                    onDismiss()
                    nav.onOpenProfile(author.handle)
                }
            }
            if (!isSelf) ReportAction(state, onReport) { viewModel.cancelReport(onDismiss) }
            state.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Report, or cancel the report you already filed.
 *
 * Drawn only once the server has said which — and last in the sheet, so a row
 * appearing cannot shove the others out from under a thumb already moving.
 */
@Composable
private fun ReportAction(state: PersonUiState, onReport: () -> Unit, onCancel: () -> Unit) {
    if (!state.reportKnown) return
    if (state.openReportId == null) {
        MessageSheetAction("Report message", onClick = onReport)
    } else {
        MessageSheetAction(if (state.busy) "Cancelling…" else "Cancel my report", onClick = onCancel)
    }
}

@Composable
private fun PersonHeader(author: Author, baseUrl: String?) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MessageAvatar(
            url = mediaUrl(baseUrl, author.avatarPath),
            initial = author.displayName.firstOrNull(),
        )
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(text = author.displayName, style = MaterialTheme.typography.titleMedium)
            if (author.handle.isNotBlank()) {
                Text(
                    text = "@${author.handle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
