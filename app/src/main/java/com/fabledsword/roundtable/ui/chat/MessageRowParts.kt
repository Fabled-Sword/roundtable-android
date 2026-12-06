package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.util.clockTime

/*
 * What a message row is MADE of: the name over it, the face beside it, and the
 * receipt under the viewer's own.
 *
 * Split out of ChatRoomScreen.kt when a message grew a nested body column and
 * MessageRow went past detekt's sixty lines. The line is worth drawing anyway,
 * and it is the same one RoomRowMarks.kt draws for the rail: that file is the
 * room and how its transcript is built, this is the furniture inside one row.
 */

/** Who said it, and when — or, for something not yet handed over, where it is.
 *  Split out of [MessageRow], which was at detekt's body-length ceiling. */
@Composable
internal fun MessageByline(message: ChatMessage, delivery: Delivery) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = message.author?.displayName?.takeIf { it.isNotBlank() } ?: "Unknown",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        // When, beside who. Until it is handed over, the delivery state takes
        // the time's place: "Sending…" and "Not sent" are what matters about a
        // message that has no settled time yet.
        if (delivery == Delivery.SENT) {
            Text(
                text = clockTime(message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                text = deliveryLabel(delivery, message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = if (delivery == Delivery.FAILED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        if (message.pinned) {
            Text(text = "📌", style = MaterialTheme.typography.labelSmall)
        }
        if (message.edited && !message.removed) {
            Text(
                text = "(edited)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}



/** [onClick] makes the face a way into the person behind it (see PersonSheet).
 *  Null where there is nobody to open — an unknown sender, or the sheet's own
 *  header, which is already about that person. */
@Composable
internal fun MessageAvatar(
    url: String?,
    initial: Char?,
    onClick: (() -> Unit)? = null,
    // Read aloud in place of "button": a face with no label is a control a
    // screen reader cannot describe.
    clickLabel: String? = null,
) {
    Box(
        modifier = Modifier
            .size(AVATAR_SIZE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(onClickLabel = clickLabel, onClick = onClick)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(text = initial?.uppercase() ?: "?", style = MaterialTheme.typography.labelLarge)
        }
    }
}





@Composable
internal fun SeenRow(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

/** The face, and the width a grouped row holds open where the face would be.
 *  One constant shared by both, because a spacer that drifts from the avatar is
 *  a left edge that steps in and out down a run of messages. */
internal val AVATAR_SIZE = 36.dp

/** How far the words sit in from the name above them. Enough to read as a child
 *  of it, small enough that a phone still has a line's worth of width. */
internal val BODY_INDENT = 12.dp
