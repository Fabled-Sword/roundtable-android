package com.fabledsword.roundtable.ui.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.models.wire.PhotoOrigin
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.util.renditionAtLeast
import com.fabledsword.roundtable.ui.common.rememberNow
import kotlinx.datetime.Instant

/** Tiles per row. Three keeps a thumbnail big enough to recognise a face on a
 *  phone, which is the whole point of a grid over a list. */
const val GRID_COLUMNS = 3
private const val THUMB_PX = 320

/**
 * Emit a photo grid into a LazyColumn as chunked rows.
 *
 * Rows rather than `LazyVerticalGrid` because these sit inside an existing
 * scrolling profile — nesting two lazy scrollers in the same direction isn't
 * allowed, and forcing a fixed height on the grid would either clip photos or
 * leave dead space. Chunking keeps it lazy anyway.
 */
fun LazyListScope.photoGridRows(
    photos: List<Photo>,
    baseUrl: String?,
    ownerView: Boolean,
    onOpen: (Int) -> Unit,
) {
    val rows = photos.chunked(GRID_COLUMNS)
    rows.forEachIndexed { rowIndex, row ->
        item(key = "photo-row-${row.first().id}") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEachIndexed { col, photo ->
                    PhotoTile(
                        photo = photo,
                        baseUrl = baseUrl,
                        ownerView = ownerView,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(rowIndex * GRID_COLUMNS + col) },
                    )
                }
                // Keep the last row's tiles the same width as every other row's
                // rather than letting two photos stretch across the screen.
                repeat(GRID_COLUMNS - row.size) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun PhotoTile(
    photo: Photo,
    baseUrl: String?,
    ownerView: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // Hoisted out of the `semantics` lambda: that block is not composable
    // context, so the clock has to be read here.
    val description = describePhoto(photo, rememberNow())
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        AsyncImage(
            model = mediaUrl(baseUrl, renditionAtLeast(photo.renditions, THUMB_PX)),
            // The Box already carries the description; a second one here would
            // make a screen reader announce every tile twice.
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        // Only its owner ever sees a private tile, so this marker is only ever
        // shown to them — it explains why nobody else mentions the photo.
        if (ownerView && photo.visibility == "private") {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = "Hidden from your profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(14.dp),
            )
        }
    }
}

/** Alt text: where a photo came from and when.
 *
 *  Photos carry no captions, so this is the only honest description available —
 *  and it beats a screen reader saying "Photo" forty times down a grid. */
fun describePhoto(photo: Photo, now: Instant): String {
    val origin = if (photo.source == "direct") "Uploaded" else "Shared"
    val age = photo.createdAt?.let { relativeTime(it, now) }.orEmpty()
    val who = photo.owner?.displayName?.takeIf { it.isNotBlank() }
    return listOfNotNull(origin, age.takeIf { it.isNotEmpty() }, who?.let { "by $it" })
        .joinToString(" ")
}

/** How to name where a photo was posted, or null to say nothing.
 *
 *  **Null means the server declined to tell this viewer**, because a room's name
 *  is information in its own right — a private group's existence, a DM
 *  partner's identity. The caller must render nothing at all: a "hidden
 *  channel" placeholder would confirm the room exists. */
fun originLabel(origin: PhotoOrigin?): String? {
    val label = origin?.label?.takeIf { it.isNotBlank() } ?: return null
    val named = if (origin.kind == "dm") label else "#$label"
    return origin.groupName?.let { "$named · $it" } ?: named
}
