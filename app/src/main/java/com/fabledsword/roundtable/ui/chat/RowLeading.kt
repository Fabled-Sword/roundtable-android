package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** What a room row wears at its left. */
@Immutable
internal sealed interface RowLeading {
    /** A direct message: the other person's face. */
    data class Person(val url: String?) : RowLeading

    /** One of the community's own channels — a place, so a hash, not a face. */
    data object Channel : RowLeading

    /** A channel listed under its space's heading. */
    data object Nested : RowLeading

    /** A space folded to one row because its lone channel only repeats its
     *  name (see [loneEcho]) — the space's own picture stands for both. */
    data class Space(val name: String, val url: String?) : RowLeading
}

/**
 * What a room row wears at its left, and how far in it starts.
 *
 * A channel inside a space is drawn as a CHILD of it: a small hash, pushed in so
 * it begins exactly where the space's name begins. Everything else — a person, a
 * channel belonging to no space — stays flush, because it has no parent on
 * screen to sit beneath.
 *
 * The opposite — a small space tile above full-size room slots, every row
 * flush — draws a child twice the size of its parent, and nothing reads as
 * nested at all.
 *
 * Only a face or a picture takes the full 44dp square. A community channel's
 * hash keeps the slot's WIDTH, so channel names start where people's names do,
 * but not its height: in a 44dp disc a one-line row is 76dp tall, and three
 * channels fill half the phone.
 */
@Composable
internal fun RoomLeading(leading: RowLeading) {
    when (leading) {
        is RowLeading.Person -> RoomAvatar(url = leading.url, isPerson = true)
        is RowLeading.Space -> SpaceTile(name = leading.name, url = leading.url, size = ROW_SLOT)
        RowLeading.Channel -> Box(modifier = Modifier.width(ROW_SLOT), contentAlignment = Alignment.Center) {
            ChannelHash()
        }
        RowLeading.Nested -> {
            Spacer(modifier = Modifier.width(NESTED_INDENT))
            ChannelHash()
        }
    }
}

@Composable
private fun ChannelHash() {
    Icon(
        imageVector = Icons.Outlined.Tag,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(HASH_GLYPH),
    )
}

/** Subordinate to a face or a space's tile rather than competing with them. */
private val HASH_GLYPH = 20.dp

/**
 * How far a space's channel is pushed in.
 *
 * Sized so the hash begins exactly where the space's NAME begins, which also
 * clears the tile hanging down from the heading above: a row's own padding, pip
 * and gaps put its glyph at 43dp, and SpaceBlock puts the tile's right edge at
 * 16 + 24 (chevron) + 8 + 56 (tile) = 104dp with the name 8dp after it. 43 + 69
 * = 112. A tuned constant rather than a runtime derivation — both layouts are
 * fixed constants, so if either moves this is the line that moves with it.
 */
private val NESTED_INDENT = 69.dp
