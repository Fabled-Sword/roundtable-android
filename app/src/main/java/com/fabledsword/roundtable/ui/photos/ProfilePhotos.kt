package com.fabledsword.roundtable.ui.photos

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.media.PhotosRepository.Companion.TAGGED
import com.fabledsword.roundtable.media.PhotosRepository.Companion.UPLOADS
import com.fabledsword.roundtable.models.wire.PhotoBucket

/**
 * The Photos section of a profile.
 *
 * Deliberately ONE stream with a filter over it rather than separate "uploads"
 * and "shared" sections — "anything they upload personal or otherwise should
 * land in a steam of content visible in a view of their profile".
 * The buckets are where the photos were posted, the same
 * categories a channel's own gallery uses.
 *
 * A LazyListScope extension so the grid shares the profile's single scroller;
 * two nested lazy scrollers in one direction is not a thing Compose allows.
 */
fun LazyListScope.profilePhotos(
    state: ProfilePhotosUiState,
    baseUrl: String?,
    isSelf: Boolean,
    onSelectBucket: (String) -> Unit,
    onLoadMore: () -> Unit,
    onPick: () -> Unit,
    onOpen: (Int) -> Unit,
) {
    item(key = "photos-header") {
        PhotosHeader(total = state.total, isSelf = isSelf, uploading = state.uploading, onPick = onPick)
    }
    if (isSelf) {
        item(key = "photos-note") {
            // The one thing a member could otherwise get wrong about their own
            // privacy, so it is said on the surface rather than in a setting.
            Text(
                text = "Pictures you share in the main space show up here. " +
                    "Anything from a DM or a group stays hidden until you choose to show it.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            )
        }
    }
    if (state.buckets.size > 1) {
        item(key = "photos-buckets") {
            BucketChips(
                buckets = state.buckets,
                total = state.total ?: 0,
                selected = state.bucket,
                onSelect = onSelectBucket,
            )
        }
    }
    photoMessages(state, isSelf)
    // "In photos" holds OTHER people's pictures, so the owner markers follow the
    // photo rather than the page they're on.
    photoGridRows(state.photos, baseUrl, ownerView = isSelf && state.bucket != TAGGED, onOpen = onOpen)
    if (state.nextCursor != null) {
        item(key = "photos-more") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onLoadMore, enabled = !state.loading) {
                    Text(if (state.loading) "Loading…" else "Load more")
                }
            }
        }
    }
}

/** The two things a gallery says when it has nothing to show: what went wrong,
 *  or why it's empty. Split out of [profilePhotos] to keep that function under
 *  detekt's body-length ceiling, which it was already brushing. */
private fun LazyListScope.photoMessages(state: ProfilePhotosUiState, isSelf: Boolean) {
    state.error?.let { message ->
        item(key = "photos-error") {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
    if (state.photos.isEmpty() && !state.loading) {
        item(key = "photos-empty") {
            Text(
                text = emptyCopy(state.bucket, isSelf),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PhotosHeader(total: Int?, isSelf: Boolean, uploading: Boolean, onPick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = if (total != null) "Photos $total" else "Photos",
            style = MaterialTheme.typography.titleMedium,
        )
        if (isSelf) {
            TextButton(onClick = onPick, enabled = !uploading) {
                Text(if (uploading) "Uploading…" else "Add photo")
            }
        }
    }
}

/** Where they were posted IS the category. A scrolling chip row rather than a
 *  segmented control, because the option count is however many channels someone
 *  posts in. */
@Composable
private fun BucketChips(
    buckets: List<PhotoBucket>,
    total: Int,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BucketChip(label = "All", count = total, key = "", selected = selected, onSelect = onSelect)
        buckets.forEach { bucket ->
            BucketChip(
                label = bucketLabel(bucket),
                count = bucket.count,
                key = bucket.key,
                selected = selected,
                onSelect = onSelect,
            )
        }
    }
}

@Composable
private fun BucketChip(
    label: String,
    count: Int,
    key: String,
    selected: String,
    onSelect: (String) -> Unit,
) {
    FilterChip(
        selected = selected == key,
        onClick = { onSelect(key) },
        label = { Text("$label $count") },
        colors = FilterChipDefaults.filterChipColors(),
    )
}

private fun bucketLabel(bucket: PhotoBucket): String {
    // Both reserved buckets have a null room id and carry their own label from
    // the server, so switch on the key — testing roomId would render "In
    // photos" as "Uploads".
    if (bucket.key == UPLOADS || bucket.key == TAGGED) {
        return bucket.label?.takeIf { it.isNotBlank() } ?: "Photos"
    }
    val name = bucket.label?.takeIf { it.isNotBlank() } ?: "Channel"
    // Several spaces each have a `general`, so the space name disambiguates.
    return bucket.groupName?.let { "$name · $it" } ?: name
}

private fun emptyCopy(bucket: String, isSelf: Boolean): String = when {
    !isSelf -> "No photos to see here."
    bucket == TAGGED -> "Nobody has said you're in a photo yet."
    bucket == UPLOADS -> "You haven't uploaded any photos yet."
    bucket.isNotEmpty() -> "Nothing from here yet."
    else -> "No photos yet. Add one, or share a picture in a channel."
}

/** Remembers an image picker wired to [onPicked]. Kept beside the section so
 *  the profile screen doesn't grow a second reason to know about media. */
@Composable
fun rememberPhotoPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        uri?.let(onPicked)
    }
    return { launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
}
