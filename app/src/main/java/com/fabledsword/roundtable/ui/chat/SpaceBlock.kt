package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.util.mediaUrl

/**
 * A space and its channels, drawn as ONE block so the space's tile can reach
 * down into them.
 *
 * The tile is the biggest thing in the list on purpose — bigger than a person's
 * face, bigger than a community channel's slot — and it hangs below its own
 * heading line into the first channel row beneath it. That overhang is the
 * whole point: it is what says these rows are INSIDE this thing rather than
 * merely after it. A tile that stopped at the heading's edge left the nesting
 * to be inferred from indentation alone, and a reader expects the tile to reach
 * into the row below.
 *
 * Drawn last, over the rows rather than beside them, for two reasons: the rows
 * keep their full width — so a tap near the left edge still opens the channel,
 * and the dividers still run the whole way — and the overhang needs to sit ON
 * the row below rather than push it aside. The tile has no click of its own, so
 * touches fall through to whatever it covers.
 */
@Composable
@Suppress("LongParameterList")
internal fun SpaceBlock(
    space: SpaceSection,
    selfId: String?,
    baseUrl: String?,
    actions: RoomActions,
    open: Boolean,
    onToggle: () -> Unit,
    onOpenRoom: (String, String) -> Unit,
    inVoice: Map<String, Int>,
) {
    // A space whose one channel only repeats its name is one row, not a heading
    // over a list of one.
    space.loneEcho()?.let { room ->
        RoomListItem(
            room, selfId, baseUrl, actions, onOpenRoom,
            inVoice[room.id] ?: 0, foldedInto = space,
        )
        return
    }
    // Shut, there is no row for the tile to hang into, so the block itself has
    // to be tall enough to hold it — otherwise the overhang would spill onto
    // whatever section comes next.
    Box(modifier = Modifier.heightIn(min = TILE_TOP + SPACE_TILE)) {
        Column {
            SpaceHeaderLine(
                space = space,
                open = open,
                onClick = onToggle,
                // A shut space must not hide a live call any more than it hides
                // an unread message — and unlike unread, a call stops being true
                // if you wait.
                live = space.rooms.any { (inVoice[it.id] ?: 0) > 0 },
            )
            if (open) {
                // The only rows that indent: they have a parent on screen to
                // indent UNDER. A community channel's heading is a word, not a
                // tile, so there is nothing for it to sit beside.
                space.rooms.forEach { room ->
                    RoomListItem(
                        room, selfId, baseUrl, actions, onOpenRoom,
                        inVoice[room.id] ?: 0, nested = true,
                    )
                }
            }
        }
        SpaceTile(
            name = space.name,
            url = mediaUrl(baseUrl, space.avatarPath),
            modifier = Modifier.padding(start = TILE_START, top = TILE_TOP),
        )
    }
}

/**
 * The heading line: the control that shuts the space, its name, and — shut or
 * open — whether there is anything unread inside.
 *
 * A fixed height rather than padding around its contents, because the tile
 * overhang is measured from it: how far the tile reaches into the row below is
 * (TILE_TOP + SPACE_TILE) - HEADER_LINE, and that has to be a number, not
 * whatever the tallest glyph on the line happened to be this frame.
 *
 * The line leaves a tile-shaped gap rather than drawing the tile, so the name
 * lands to its right by ordinary layout instead of a second tuned constant.
 */
@Composable
private fun SpaceHeaderLine(
    space: SpaceSection,
    open: Boolean,
    onClick: () -> Unit,
    live: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(HEADER_LINE)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (open) Icons.Outlined.ExpandMore else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = if (open) "Collapse ${space.name}" else "Expand ${space.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(SPACE_TILE))
        Text(
            text = space.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        // Shut, this is the only thing left saying a call is happening in there.
        // Drawn alongside the marks below rather than instead of them: what you
        // missed and what is happening now are different facts, and a space can
        // carry both at once.
        if (live) {
            Icon(
                imageVector = Icons.Outlined.Headphones,
                contentDescription = "A call is live in ${space.name}",
                tint = MaterialTheme.colorScheme.primary,
                // A mark, not a tile — it was once sized off the tile, which
                // meant growing the tile silently grew this too.
                modifier = Modifier.size(HEADER_MARK),
            )
        }
        // The heading follows the same ranking as the rows beneath it: a number
        // only when somebody in there addressed you, a plain mark otherwise.
        // That is what makes a shut space safe to leave shut — closing a section
        // can hide a conversation, but never hides that one was for you.
        if (space.mentions > 0) {
            UnreadBadge(space.mentions)
        } else {
            UnreadPip(space.unread > 0)
        }
    }
}

/** A space's own picture, or the letter drawn in its place. Full size on a
 *  heading; a row's slot when the space is folded to one row. */
@Composable
internal fun SpaceTile(name: String, url: String?, modifier: Modifier = Modifier, size: Dp = SPACE_TILE) {
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant),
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
                text = name.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The parent, and it should look like one.
 *
 * Bigger than a person's face (44dp) and far bigger than a channel's hash,
 * because it is the only thing on screen that OWNS other rows. It started at
 * 22dp — smaller than the children it contained — which is the opposite of what
 * a hierarchy should look like.
 */
private val SPACE_TILE = 56.dp

/** Aligned with the chevron's top edge: the heading line is [HEADER_LINE] tall
 *  and a chevron is 24dp, so both start 8dp down. */
private val TILE_TOP = 8.dp

/** Where the tile sits: the row's own 16dp, the 24dp chevron, and the line's
 *  8dp gap. Its right edge is therefore 104dp, which is what puts the name — and
 *  a nested channel's hash, see RowLeading.kt — at 112dp. */
private val TILE_START = 48.dp

/** Fixed, so the overhang below it is a known 24dp rather than a side effect. */
private val HEADER_LINE = 40.dp

private val HEADER_MARK = 20.dp
