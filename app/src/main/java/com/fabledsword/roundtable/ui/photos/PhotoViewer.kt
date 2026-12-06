package com.fabledsword.roundtable.ui.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.util.bestRendition
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.ui.common.rememberNow

private const val SCRIM_ALPHA = 0.94f

/**
 * One photo, full screen, with the rest a swipe away.
 *
 * [ownerView] gates the controls: this is the only place a member manages their
 * own photos. A channel gallery passes false — managing a picture belongs on
 * the profile that owns it, not in a room full of other people's.
 */
@Composable
fun PhotoViewer(
    photos: List<Photo>,
    startIndex: Int,
    baseUrl: String?,
    ownerView: Boolean,
    onClose: () -> Unit,
    onSetVisibility: (Photo, String) -> Unit = { _, _ -> },
    onDelete: (Photo) -> Unit = {},
    // The viewer took THEMSELVES out of this photo. Distinct from a delete: the
    // picture still exists, it just stops belonging to an "In photos" bucket.
    onLeft: (Photo) -> Unit = {},
) {
    if (photos.isEmpty()) return
    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, photos.lastIndex),
        pageCount = { photos.size },
    )
    var confirmingDelete by remember { mutableStateOf(false) }
    val current = photos.getOrNull(pager.currentPage)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA)),
        ) {
            val now = rememberNow()
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                AsyncImage(
                    model = mediaUrl(baseUrl, bestRendition(photos[page].renditions)),
                    contentDescription = describePhoto(photos[page], now),
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            ViewerTopBar(
                position = "${pager.currentPage + 1} of ${photos.size}",
                onClose = onClose,
                modifier = Modifier.align(Alignment.TopCenter),
            )
            current?.let { photo ->
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoPeopleRow(assetId = photo.id, onLeft = { onLeft(photo) })
                    ViewerFooter(
                        photo = photo,
                        ownerView = ownerView,
                        onToggleVisibility = {
                            onSetVisibility(photo, if (photo.visibility == "members") "private" else "members")
                        },
                        onDelete = { confirmingDelete = true },
                    )
                }
            }
        }
    }

    if (confirmingDelete && current != null) {
        DeleteConfirm(
            onCancel = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                onDelete(current)
            },
        )
    }
}

@Composable
private fun ViewerTopBar(position: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White)
        }
        Text(text = position, color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ViewerFooter(
    photo: Photo,
    ownerView: Boolean,
    onToggleVisibility: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = describePhoto(photo, rememberNow()),
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
        )
        // Where it was posted — and NOTHING when the server withheld that, since
        // a "hidden channel" note would confirm the room exists.
        originLabel(photo.origin)?.let { where ->
            Text(
                text = "in $where",
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (ownerView) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onToggleVisibility) {
                    Text(if (photo.visibility == "members") "Hide from profile" else "Show on profile")
                }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
            if (photo.visibility == "private") {
                // Said plainly, because the opposite is the natural assumption:
                // hiding a photo takes it off the profile and leaves it exactly
                // where it was shared. Nothing here can un-share something.
                Text(
                    text = "Hidden from your profile. Still visible where you shared it.",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun DeleteConfirm(onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Delete this photo?") },
        text = {
            Text(
                "The file itself is removed. Anywhere you shared it — a channel, a message — " +
                    "will be left with a broken picture. This can't be undone.\n\n" +
                    "To take it off your profile but leave it where you shared it, hide it instead.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
