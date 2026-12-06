package com.fabledsword.roundtable.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A line of secondary text: the count under a list, the "nothing here yet", the
 * aside that explains a control without competing with it.
 *
 * Hoisted at the fourth copy. Three files had written the identical five lines
 * privately — GroupEventsSection, ConnectedAccountsSection, and the shared-ground
 * section that made it four — which is the point at which "everyone happens to
 * pick bodySmall + onSurfaceVariant" stops being a coincidence and starts being
 * a decision worth keeping in one place. InvitesScreen's own version was a
 * different size doing a different job and stayed where it was, under a name
 * that says so.
 */
@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
