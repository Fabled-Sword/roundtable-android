package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.util.LinkCard
import com.fabledsword.roundtable.util.mediaUrl

/**
 * A link preview, drawn as a card.
 *
 * Host, title and description are three lines, not one run of link text,
 * because they answer three different questions: where this goes, what is
 * there, and what it says.
 *
 * Shared by the transcript and the feed rather than living beside either. The
 * card is the same object on both surfaces and the server has already made
 * every decision that differs between them ([LinkCard.hero], [LinkCard.embeddable]),
 * so two copies could only drift apart.
 *
 * Tapping opens the link — including for an embeddable one. The web swaps in a
 * sandboxed player in place of the card; this client has nowhere to put one, and
 * handing a video to the browser (which owns full-screen, picture-in-picture and
 * the session cookie) beats a cramped player in a transcript row. The play badge
 * still earns its place: it says "this is a video", which is worth knowing
 * before you tap.
 */
@Composable
fun LinkCardRow(card: LinkCard, baseUrl: String?) {
    val uriHandler = LocalUriHandler.current
    val thumb = card.thumbnailUrl?.let { mediaUrl(baseUrl, it) }
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable { uriHandler.openUri(card.url) },
    ) {
        // Hero: the picture IS the content, so it leads at full width. The
        // server decides this from the source image's real dimensions — a
        // small or dimensionless preview stays a side thumbnail, because
        // blowing one up to full width only shows how little there was.
        if (card.hero && (thumb != null || card.embeddable)) {
            CardHeroMedia(thumb, card.embeddable)
            CardText(card, Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
        } else {
            Row(modifier = Modifier.fillMaxWidth()) {
                if (thumb != null) {
                    CardSideThumb(thumb, card.embeddable)
                }
                CardText(card, Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
    }
}

@Composable
private fun CardHeroMedia(thumb: String?, embeddable: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            // The same 16:9 box the web card uses, so a frame that was cropped
            // to fit there is cropped the same way here.
            .aspectRatio(HERO_ASPECT)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (thumb != null) {
            AsyncImage(
                model = thumb,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        if (embeddable) {
            PlayBadge()
        }
    }
}

@Composable
private fun CardSideThumb(thumb: String, embeddable: Boolean) {
    Box(
        modifier = Modifier
            .width(SIDE_THUMB_WIDTH)
            // A square rather than the image's own ratio: the card's height is
            // driven by its text, and letting a portrait thumbnail set it
            // instead leaves the words floating in whitespace — the same thing
            // the web card's absolutely-positioned thumb exists to prevent.
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = thumb,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        if (embeddable) {
            PlayBadge()
        }
    }
}

@Composable
private fun PlayBadge() {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.inverseOnSurface,
        )
    }
}

@Composable
private fun CardText(card: LinkCard, modifier: Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (card.host.isNotBlank()) {
            Text(
                text = card.host,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = card.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = TITLE_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (card.description.isNotBlank()) {
            Text(
                text = card.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Capped because a description is somebody else's marketing copy
                // and arrives at whatever length they chose — the screenshot that
                // prompted this had a whole tracklist in it.
                maxLines = DESC_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val HERO_ASPECT = 16f / 9f
private val SIDE_THUMB_WIDTH = 96.dp
private const val TITLE_MAX_LINES = 2
private const val DESC_MAX_LINES = 3
