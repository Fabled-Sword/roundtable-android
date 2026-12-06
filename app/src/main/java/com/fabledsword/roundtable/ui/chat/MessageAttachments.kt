package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.util.BodyAttachment
import com.fabledsword.roundtable.util.ForwardedCard
import com.fabledsword.roundtable.util.InlineImage
import com.fabledsword.roundtable.util.formatBytes
import com.fabledsword.roundtable.util.inlineAttachments
import com.fabledsword.roundtable.util.inlineImages
import com.fabledsword.roundtable.util.mediaUrl

/**
 * Everything a message carries that isn't text: its pictures, then its files.
 *
 * Lifted out of `MessageBody` when adding files pushed that composable up
 * against detekt's 60-line method ceiling. It lives here rather than beside it
 * because ChatRoomScreen.kt is already at the per-file function ceiling too, and
 * because this is what this file is about.
 */
@Composable
internal fun MessageMedia(
    bodyHtml: String,
    baseUrl: String?,
    localImage: String?,
    pendingFile: String?,
    revealed: Boolean,
    // Whether this message is new enough for its animations to start
    // themselves. The decision is the transcript's (chat/AutoplayWindow.kt) and
    // has to be: it depends on where this message sits among the others.
    autoplay: Boolean = false,
) {
    // A queued picture has no server URL yet — it is a file of ours, and Coil
    // reads it the same way. Showing it beats showing a caption floating above
    // nothing while the upload waits for a signal. It has one size and never
    // animates; a sent one has up to three — the rendition the transcript
    // draws, the full one the viewer opens, and the file that moves.
    val sources = localImage?.let { listOf(InlineImage(src = it, full = it)) }
        ?: inlineImages(bodyHtml, revealSpoilers = revealed).mapNotNull { image ->
            val drawn = mediaUrl(baseUrl, image.src) ?: return@mapNotNull null
            InlineImage(
                src = drawn,
                full = mediaUrl(baseUrl, image.full) ?: drawn,
                animated = image.animated?.let { mediaUrl(baseUrl, it) },
            )
        }
    var viewing by remember { mutableStateOf<String?>(null) }
    sources.forEach { image ->
        InlinePicture(
            drawn = image.src,
            full = image.full,
            animated = image.animated,
            autoplay = autoplay,
            // …and the FULL one on tap, which is the whole point of capping: the
            // viewer becomes the one place full resolution is fetched, one
            // picture at a time, because somebody asked.
            onOpen = { viewing = it },
        )
    }
    // The other half of the cap. Bounding how big a picture draws is only fair
    // if there is somewhere to see the whole thing.
    viewing?.let { url ->
        ImageViewerDialog(url) { viewing = null }
    }
    // A file, the same way round: our own name for it while it is queued, the
    // server's rendered anchor once it has landed.
    if (pendingFile != null) {
        PendingAttachmentRow(pendingFile)
    } else {
        inlineAttachments(bodyHtml).forEach { AttachmentRow(it, baseUrl) }
    }
}


/**
 * One picture, as big as the screen allows.
 *
 * A plain Dialog rather than a full-screen route: it is a look, not a place —
 * back dismisses it, it does not belong in the back stack as somewhere you
 * navigated to, and the transcript stays exactly where it was underneath.
 *
 * `usePlatformDefaultWidth = false` because the default caps a dialog at a
 * "reasonable" width, which is the opposite of what this is for.
 */
@Composable
private fun ImageViewerDialog(url: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.92f))
                // Tapping the surround closes it, the same as the scrim on the
                // web viewer. No ripple: this is a dismiss target, not a button.
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(12.dp),
                // Fit again, and deliberately not enlarging past the source: a
                // small picture stretched to fill a phone screen is worse than
                // the small picture.
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/**
 * An attached file in the transcript.
 *
 * Deliberately not a link inside the text. The web client can hand a browser an
 * anchor and let it download; here the row IS the affordance, and tapping it
 * hands the address to the browser — which already carries the session cookie
 * this app signed in with, and which owns the download notification, the resume,
 * and the "open with" that follows. Re-implementing any of that inside a chat
 * screen would be worse at all four.
 */
@Composable
internal fun AttachmentRow(attachment: BodyAttachment, baseUrl: String?) {
    val uriHandler = LocalUriHandler.current
    val target = baseUrl?.trimEnd('/')?.plus(attachment.href)
    AttachmentPlate(
        filename = attachment.filename,
        // Zero is what a body without the attribute reads as. Saying "0 B" would
        // be a claim about the file; saying nothing is the truth.
        caption = attachment.byteSize.takeIf { it > 0 }?.let(::formatBytes),
        onClick = target?.let { { uriHandler.openUri(it) } },
    )
}

/**
 * The same row for a file this device has not managed to send yet.
 *
 * A queued picture can show itself — the copy is right there — but a file has
 * nothing to show but its name, so that is what this says, plus the fact that it
 * is still on its way. Not tappable: there is nothing at the other end yet.
 */
@Composable
internal fun PendingAttachmentRow(filename: String) {
    AttachmentPlate(filename = filename, caption = "Sending…", onClick = null)
}

/**
 * A message somebody forwarded here, drawn as a quotation.
 *
 * Deliberately not an attachment plate. A forward is somebody's words said
 * elsewhere, so it reads like a quote — a rule down the left, the attribution
 * small above it — rather than like an advert for another place. Tapping opens
 * the room it came from, at that message.
 *
 * [ForwardedCard.compact] is the SERVER's sizing decision (one forward renders
 * full, several render compact), so both clients agree without either deciding.
 */
@Composable
internal fun ForwardedCardRow(card: ForwardedCard, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (card.compact) 1.dp else 3.dp)
            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
            .clickable(onClick = onOpen)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(start = 8.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
    ) {
        Spacer(
            modifier = Modifier
                .padding(end = 8.dp)
                .width(2.dp)
                .heightIn(min = 18.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        )
        Column {
            Text(
                text = card.head,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (card.excerpt.isNotBlank()) {
                Text(
                    text = card.excerpt,
                    style = MaterialTheme.typography.bodySmall,
                    // Compact means several of these in one message: one line
                    // each, because at that density WHO said it is what you scan
                    // for and the words only tell them apart.
                    maxLines = if (card.compact) 1 else FORWARD_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private const val FORWARD_MAX_LINES = 6

@Composable
private fun AttachmentPlate(filename: String, caption: String?, onClick: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .let { if (onClick == null) it else it.clickable(onClick = onClick) }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            Icons.Outlined.AttachFile,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = filename,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                // Middle, not end: the extension is the most useful part of a
                // long filename and it lives at the tail, so an end-ellipsis
                // eats exactly the part worth keeping.
                overflow = TextOverflow.MiddleEllipsis,
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A message from someone this viewer blocked.
 *
 * Lives here rather than in ChatRoomScreen.kt because that file is at detekt's
 * per-file function ceiling, and this is the same family of thing: what a
 * message row draws when it must not draw the message.
 */
@Composable
internal fun BlockedMessageRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The avatar's width, kept empty, so the tombstone sits on the same
        // left edge as every other message rather than starting a new one.
        Spacer(Modifier.width(AVATAR_WIDTH))
        Text(
            text = "Blocked message",
            style = MaterialTheme.typography.bodySmall,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val AVATAR_WIDTH = 36.dp
