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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.VoiceParticipant
import com.fabledsword.roundtable.util.mediaUrl

/*
 * What a room shows about a call you are NOT in.
 *
 * Its own file because VoiceCallBar.kt reached detekt's eleven functions, but
 * the line is the honest one either way: that file is the call you are in —
 * controls, tiles, screen share — and this is the three lines shown to somebody
 * who has not joined.
 */

/**
 * Who is in this room's call, for somebody who has not joined it.
 *
 * Faces and nothing else about the CALL. A viewer outside it has no audio from
 * anyone — speaking is worked out per listener from each peer's own track — so
 * there is no ring to draw and no mute state to report: someone outside the
 * call just sees the people in it. Joining stays on the header button.
 *
 * A face is still a face, though, and like every face in the app it can be
 * tapped. It opens the same person sheet a face in the transcript does —
 * message, or go to their profile — which is about the person and not about
 * the call.
 */
@Composable
internal fun WhoIsInTheCall(
    people: List<VoiceParticipant>,
    baseUrl: String?,
    onOpenPerson: (Author) -> Unit,
) {
    if (people.isEmpty()) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Call,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(ROSTER_GLYPH),
        )
        people.take(MAX_FACES).forEach { person ->
            RosterFace(
                url = mediaUrl(baseUrl, person.avatarPath),
                name = person.name.ifBlank { "Someone" },
                onClick = { onOpenPerson(person.toAuthor()) },
            )
        }
        Text(
            text = rosterLabel(people),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Ana", "Ana and Boris", "Ana, Boris and 3 others" — a phone row has space for
 *  a few names, and a count is a better answer than a truncated list. */
private fun rosterLabel(people: List<VoiceParticipant>): String {
    val names = people.map { it.name.ifBlank { "Someone" } }
    return when {
        names.size == 1 -> names[0]
        names.size <= MAX_FACES -> "${names.dropLast(1).joinToString(", ")} and ${names.last()}"
        else -> "${names.take(MAX_FACES).joinToString(", ")} and ${names.size - MAX_FACES} others"
    }
}

/** The roster's identity, as the rest of the app spells a person. The two shapes
 *  say the same four things; only the field names differ, because one comes off
 *  the voice wire and one off the REST one. */
internal fun VoiceParticipant.toAuthor(): Author =
    Author(id = id, displayName = name, handle = handle, avatarPath = avatarPath)

@Composable
private fun RosterFace(url: String?, name: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(ROSTER_FACE)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            // The face IS the button, so it has to announce whose it is —
            // otherwise a screen reader offers three identical targets.
            .semantics { contentDescription = name },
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
            Text(
                text = name.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

private val ROSTER_FACE = 20.dp
private val ROSTER_GLYPH = 16.dp
private const val MAX_FACES = 3
