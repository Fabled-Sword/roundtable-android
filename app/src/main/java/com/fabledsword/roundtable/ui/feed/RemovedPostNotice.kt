package com.fabledsword.roundtable.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.util.relativeTime
import com.fabledsword.roundtable.ui.common.rememberNow
import kotlinx.datetime.Instant

/**
 * A post that was taken down, still readable by its author or a moderator.
 *
 * **This is not a rare screen.** The feed returns your OWN removed posts — the
 * server's filter is `deleted_at IS NULL OR author_id = you` — so without this,
 * deleting your own promotion and pulling to refresh brings it back looking
 * exactly like a live one. That was the state of the Android client until now.
 *
 * Mirrors the web's RemovedNotice.vue: a muted frame around the original body
 * rather than a replacement for it, because the point is that the author and
 * moderators can still *read* what was removed.
 */
@Composable
fun RemovedPostNotice(
    post: Post,
    canRestore: Boolean,
    onRestore: () -> Unit,
    onHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = SURFACE_ALPHA))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = removalLabel(post, rememberNow()),
                style = MaterialTheme.typography.labelMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (canRestore) {
                TextButton(onClick = onRestore) { Text("Restore") }
            }
            // Offered on a removed post specifically: the server keeps the
            // history readable to exactly the people who can still see this,
            // and "what did it say before it went" is the question a takedown
            // raises.
            TextButton(onClick = onHistory) { Text("View history") }
        }
        // The body stays, muted. Everything else a live card carries — tags,
        // reactions — does not: there is nothing to react to on a post that
        // isn't there any more.
        if (post.bodyHtml.isNotBlank()) {
            PostBody(html = post.bodyHtml, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Removed by Alice · 3h", or just "Removed" when the server withheld either
 *  half. Never invents a name: `removed_by` is null for an older row whose
 *  remover is unknown, and "Removed by Someone" would read as a real account. */
fun removalLabel(post: Post, now: Instant): String {
    val who = post.removedBy?.displayName?.takeIf { it.isNotBlank() }?.let { " by $it" }.orEmpty()
    val age = post.removedAt?.let { relativeTime(it, now) }?.takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
    return "Removed$who$age"
}

/**
 * May this viewer put the post back?
 *
 * Mirrors the server exactly (`content/routes.py::restore`): a moderator can
 * restore anything, and an author can restore only what they removed
 * themselves — a moderator's takedown stays down. Computed rather than assumed
 * so the button never appears where it would 403.
 */
fun canRestorePost(post: Post, currentUserId: String?, canModerate: Boolean): Boolean {
    if (!post.removed) return false
    val isOwn = currentUserId != null && post.author?.id == currentUserId
    return canModerate || (isOwn && post.removedBy?.id == currentUserId)
}

private const val SURFACE_ALPHA = 0.4f
