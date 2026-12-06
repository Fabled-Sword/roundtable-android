package com.fabledsword.roundtable.ui.chat

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

// One picture in a message, and the two things a tap on it can mean. Split out
// of MessageAttachments.kt when animation gave a picture its own state — that
// file draws what a message CARRIES, and this is now a small component with a
// life of its own rather than one AsyncImage in a loop.

/**
 * Animation needs `ImageDecoder`, which arrived in API 28.
 *
 * Below that there is no animated-WebP support in the platform at all — not in
 * Coil, not in BitmapFactory — so 26 and 27 draw the still and are told nothing
 * about an animation they cannot play. Withheld rather than offered-and-broken:
 * a badge that does nothing when tapped is worse than no badge, and this app's
 * own rule about the retry button ("a button that always fails teaches people to
 * distrust the ones that work") applies exactly.
 */
private val ANIMATION_SUPPORTED = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

/**
 * One picture in the transcript, still or moving.
 *
 * The gesture rule, matching the web (`components/EmojiHtml.vue`) because the
 * two clients disagreeing about what a tap does on the same picture is worse
 * than either choice:
 *
 * * **paused** → the whole picture plays it
 * * **playing** (or never animated) → the whole picture opens the viewer
 *
 * Resolved that way round because the badge is a small target inside a much
 * larger one, and "I tapped the GIF and it opened full-size instead of playing"
 * is the worse miss — the picture is visibly offering to move. The cost is that
 * expanding a paused animation takes two taps, which is the right cost: the
 * second tap then opens something that moves rather than a frozen first frame.
 *
 * [autoplay] only ever STARTS it. A message drifts out of the newest-ten window
 * as others arrive, and stopping something the reader is watching would be the
 * ruder failure — so the effect below fires on the way in and does nothing on
 * the way out.
 */
@Composable
internal fun InlinePicture(
    drawn: String,
    full: String,
    animated: String?,
    autoplay: Boolean,
    onOpen: (String) -> Unit,
) {
    val movable = animated?.takeIf { ANIMATION_SUPPORTED }
    var playing by remember(drawn, movable) { mutableStateOf(false) }
    LaunchedEffect(movable, autoplay) {
        if (movable != null && autoplay) playing = true
    }
    val paused = movable != null && !playing
    // The animation, but only while it is actually running — which is the one
    // thing both the drawn source and the opened source want to know.
    val moving = movable?.takeIf { playing }
    // Swapping the model rather than stacking a second image: the still holds
    // the layout box until the animation has decoded, so nothing below jumps.
    val shown = moving ?: drawn
    // A picture that is MOVING opens moving. `full` is a still — the biggest
    // rendition of the first frame — so preferring it here would freeze an
    // animation at the moment the reader asked to see it bigger.
    val opened = moving ?: full
    Box {
        AsyncImage(
            // The SMALL one here. Drawing at a 280dp cap from the full-size
            // rendition meant fetching every pixel of every picture on screen to
            // throw most of them away.
            model = shown,
            contentDescription = if (paused) "Animation" else null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = IMAGE_MAX_HEIGHT)
                .clip(MaterialTheme.shapes.medium)
                // The label is what TalkBack reads for the action, which is how
                // the two meanings of this tap stay distinguishable without
                // sight — the web needed a focusable button for the same reason.
                .clickable(onClickLabel = if (paused) "Play this animation" else "Open this picture") {
                    if (paused) playing = true else onOpen(opened)
                },
            // Fit, NOT FillWidth. Filling the width and then capping the height
            // scales a tall picture to the column and CLIPS the overflow — the
            // bottom of the photo silently disappears. Fit makes it smaller
            // instead, which is what a cap should do: a picture you can see all
            // of, just not one that owns the whole screen.
            contentScale = ContentScale.Fit,
            // Against the text's left edge. Fit centres by default, so a tall
            // picture shrunk under the cap floated in the middle of the column,
            // out of line with the words above it.
            alignment = Alignment.TopStart,
        )
        if (paused) {
            AnimationBadge(Modifier.align(Alignment.BottomStart))
        }
    }
}

/**
 * "It can move, and tapping is how."
 *
 * Deliberately not themed. A token surface colour works against the app and
 * fails against a photograph, and this sits on an arbitrary one; an opaque dark
 * plate with white text is the one pairing legible over anything, in either
 * theme. The web badge is the same two colours for the same reason.
 *
 * Not a button and not clickable: the whole picture already is, and a second
 * target inside the first would only make the small one easy to miss.
 */
@Composable
private fun AnimationBadge(modifier: Modifier = Modifier) {
    Text(
        text = "▶ GIF",
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = modifier
            .padding(8.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(BADGE_PLATE)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

private val BADGE_PLATE = Color.Black.copy(alpha = 0.72f)

private val IMAGE_MAX_HEIGHT = 280.dp
