package com.fabledsword.roundtable.ui.announcements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Error
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.fabledsword.roundtable.models.wire.Announcement
import kotlinx.coroutines.delay

/**
 * Service announcements, at the head of the app.
 *
 * Above the nav graph rather than inside a screen, so it takes real height and
 * pushes everything under it down instead of covering any of it — and so it is
 * there wherever the reader happens to be. "The server restarts in ten minutes"
 * is most useful to the person mid-sentence in a channel; a notice that only
 * exists on the feed is one most people never see.
 *
 * It POLLS, and that is the whole design rather than a shortcut. An announcement
 * is live for a WINDOW, not delivered at a moment: nothing is fanned out when
 * the operator writes it, and no socket frame announces it, so the one whose
 * window opens in ten minutes arrives only because somebody asked again.
 * `repeatOnLifecycle(RESUMED)` earns its keep twice here — it stops the poll
 * when nobody is looking, and it RESTARTS on resume, which fetches immediately.
 * That second half is what makes unlocking the phone show the current notice.
 */
@Composable
fun AnnouncementRibbon(viewModel: AnnouncementsViewModel = hiltViewModel()) {
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.load()
                delay(POLL_MILLIS)
            }
        }
    }
    val items = viewModel.items
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        items.take(MAX_SHOWN).forEach { announcement ->
            AnnouncementBand(
                announcement = announcement,
                onDismiss = { viewModel.dismiss(announcement.id) },
            )
        }
        // Several at once is possible, and a wall of them is not an
        // announcement, it is wallpaper. The rest arrive as each one is dealt
        // with.
        val hidden = items.size - MAX_SHOWN
        if (hidden > 0) {
            Text(
                text = "and $hidden more ${if (hidden == 1) "notice" else "notices"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * One notice.
 *
 * No dates. The window is what decides whether this is on screen at all, so
 * printing it would be telling somebody why they can see the thing they can
 * see — and it would mean rendering future instants, which is its own trap
 * ([relativeTime] once read them backwards). The web's band shows
 * none either.
 */
@Composable
private fun AnnouncementBand(announcement: Announcement, onDismiss: () -> Unit) {
    // Per-band and local: expanding one is a glance, not a preference, and it
    // should not survive the notice being replaced by the next one.
    var open by remember(announcement.id) { mutableStateOf(false) }
    val tone = announcementTone(announcement.importance)
    val hasBody = announcement.body.isNotBlank()
    Surface(color = tone.container, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // A glyph AND a name, not only a colour. Colour alone would be the
            // one thing separating "we're upgrading on Sunday" from "the service
            // is down", which fails anybody who cannot tell those hues apart —
            // and the contentDescription carries the same distinction to anybody
            // who cannot see either.
            Icon(
                imageVector = tone.icon,
                contentDescription = tone.label,
                tint = tone.content,
                modifier = Modifier.padding(top = 2.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = announcement.heading,
                    style = MaterialTheme.typography.titleSmall,
                    color = tone.content,
                )
                if (hasBody) {
                    // Clamped by LINES, never by cutting the string: a rotation
                    // must not be able to lose a word, and the rest is one tap
                    // away rather than one navigation — reading the detail
                    // should not cost somebody their place.
                    Text(
                        text = announcement.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.content,
                        maxLines = if (open) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (hasBody) {
                TextButton(onClick = { open = !open }) {
                    Text(text = if (open) "Less" else "More", color = tone.content)
                }
            }
            TextButton(onClick = onDismiss) { Text(text = "Dismiss", color = tone.content) }
        }
    }
}

/** How loud a notice is, in every channel at once: a fill, a text colour, a
 *  glyph, and a word for it. */
private data class Tone(
    val container: Color,
    val content: Color,
    val icon: ImageVector,
    val label: String,
)

@Composable
private fun announcementTone(importance: String): Tone = when (importance) {
    "critical" -> Tone(
        container = MaterialTheme.colorScheme.errorContainer,
        content = MaterialTheme.colorScheme.onErrorContainer,
        icon = Icons.Outlined.Error,
        label = "Critical",
    )
    "warning" -> Tone(
        container = MaterialTheme.colorScheme.tertiaryContainer,
        content = MaterialTheme.colorScheme.onTertiaryContainer,
        icon = Icons.Outlined.Warning,
        label = "Warning",
    )
    // Anything else, including a level a newer server invented. Rendering an
    // unknown importance as the QUIET one is the safe direction to be wrong in:
    // the alternative is an ordinary notice shouting in error red.
    else -> Tone(
        container = MaterialTheme.colorScheme.primaryContainer,
        content = MaterialTheme.colorScheme.onPrimaryContainer,
        icon = Icons.Outlined.Info,
        label = "Notice",
    )
}

/** At most this many bands before the rest collapse to a count — the web's
 *  number, for the same reason: three is where a ribbon stops reading as chrome
 *  and starts eating the screen it heads. */
private const val MAX_SHOWN = 3

/** A minute. An announcement's window opens on the clock and nothing pushes it,
 *  so this interval IS the latency between the operator publishing and a phone
 *  showing it. Finer would be polling a rarely-changing list all day. */
private const val POLL_MILLIS = 60_000L
