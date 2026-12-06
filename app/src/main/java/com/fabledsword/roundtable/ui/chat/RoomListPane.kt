/*
 * The room list itself: the main space, then a section per space, and the
 * rows and context menu they are made of.
 *
 * Split from ChatScreen.kt when spaces became collapsible sections — detekt
 * caps a FILE at eleven functions and three more arrived at once. The line it
 * forced is an honest one: that file is the screen's frame (top bar, search,
 * empty states, the new-conversation button), this one is what fills it.
 */

package com.fabledsword.roundtable.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.chat.isSilenced
import com.fabledsword.roundtable.chat.lastMessagePreview
import com.fabledsword.roundtable.chat.roomTitle
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.ui.common.rememberNow
import com.fabledsword.roundtable.util.mediaUrl
import com.fabledsword.roundtable.util.relativeTime

@Composable
@Suppress("LongParameterList")
internal fun RoomList(
    sections: RoomSections,
    collapsed: Set<String>,
    onToggleSpace: (String) -> Unit,
    selfId: String?,
    baseUrl: String?,
    actions: RoomActions,
    onOpenRoom: (String, String) -> Unit,
    onOpenPromoted: () -> Unit,
    // roomId → how many people are in that room's call, absent when none are.
    inVoice: Map<String, Int>,
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // Promoted sits where you would look for it — the top of the list you
        // live in — without pretending to be a channel. It keeps its own glyph
        // and takes no hash, because it is a VIEW over every channel's
        // promotions rather than a place you can talk in, and dressing it as one
        // is the costume the web removed when it retired a fake `#general`
        // (it sits in the list, but it is still not a room).
        item(key = "promoted") { PromotedRow(onClick = onOpenPromoted) }
        // People, under a heading that says what they are.
        if (sections.people.isNotEmpty()) {
            item(key = "people-heading") { SectionHeading("Direct messages") }
        }
        items(sections.people, key = { it.id }) { room ->
            RoomListItem(room, selfId, baseUrl, actions, onOpenRoom, inVoice[room.id] ?: 0)
        }
        // Then the community's own channels, under a kind label rather than the
        // COMMUNITY'S NAME: an identity label here would sit as a peer of the
        // space headings below without being the same sort of thing, and tell a
        // newcomer nothing about what is under it.
        // The community already names itself at the top of the drawer; every
        // app that gets this right says the identity once and labels sections by
        // what they contain.
        //
        // Only when there is something above to tell it apart from. Under the
        // screen's own "Channels" title with no direct messages above it, the
        // heading said the title again.
        if (sections.communityChannels.isNotEmpty()) {
            if (sections.people.isNotEmpty()) {
                item(key = "community-heading") { SectionHeading("Channels") }
            }
            items(sections.communityChannels, key = { it.id }) { room ->
                RoomListItem(room, selfId, baseUrl, actions, onOpenRoom, inVoice[room.id] ?: 0)
            }
        }
        // Then one item per space — heading and channels together, because the
        // space's tile overhangs into the first of them and an overhang cannot
        // cross an item boundary. See SpaceBlock.kt.
        items(sections.spaces, key = { "space-${it.id}" }) { space ->
            SpaceBlock(
                space = space,
                selfId = selfId,
                baseUrl = baseUrl,
                actions = actions,
                open = space.id !in collapsed,
                onToggle = { onToggleSpace(space.id) },
                onOpenRoom = onOpenRoom,
                inVoice = inVoice,
            )
        }
    }
}

@Composable
@Suppress("LongParameterList")
internal fun RoomListItem(
    room: ChatRoom,
    selfId: String?,
    baseUrl: String?,
    actions: RoomActions,
    onOpenRoom: (String, String) -> Unit,
    inVoice: Int,
    nested: Boolean = false,
    // The space this row stands in for, when its lone channel only repeats the
    // space's name (see loneEcho) — the row then wears the space's picture.
    foldedInto: SpaceSection? = null,
) {
    // A folded row's channel IS the space, so the room's screen gets the plain
    // name rather than "The Homies · The Homies".
    val title = foldedInto?.name ?: roomTitle(room, selfId)
    // What this ROW says. A nested channel's space is named in the heading right
    // above it, so carrying it on the row too is the echo. The room's own screen
    // still gets the qualified `title` — it has no heading over it to borrow.
    val label = if (nested) roomTitle(room, selfId, qualified = false) else title
    RoomRow(
        room = room,
        title = label,
        leading = rowLeading(room, selfId, baseUrl, nested, foldedInto),
        actions = actions,
        onClick = { onOpenRoom(room.id, title) },
        inVoice = inVoice,
    )
    HorizontalDivider()
}

private fun rowLeading(
    room: ChatRoom,
    selfId: String?,
    baseUrl: String?,
    nested: Boolean,
    foldedInto: SpaceSection?,
): RowLeading = when {
    foldedInto != null -> RowLeading.Space(foldedInto.name, mediaUrl(baseUrl, foldedInto.avatarPath))
    nested -> RowLeading.Nested
    // The other person's picture. A DM is always exactly two people, so there is
    // no question of which member's face stands for the room; a channel is a
    // place and never had one.
    room.kind == "dm" -> RowLeading.Person(
        mediaUrl(baseUrl, room.members.firstOrNull { it.id != selfId }?.avatarPath),
    )
    else -> RowLeading.Channel
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomRow(
    room: ChatRoom,
    title: String,
    leading: RowLeading,
    actions: RoomActions,
    onClick: () -> Unit,
    inVoice: Int,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            // The row is as tall as what it holds: a face and its preview line,
            // or one line of name. 48dp is the touch floor, not a target — the
            // old 16dp all round made every one-line channel 76dp.
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_MIN_HEIGHT)
                .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true })
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RoomRowContent(room = room, title = title, leading = leading, inVoice = inVoice)
        }
        if (menuOpen) {
            RoomOptionsSheet(room = room, title = title, actions = actions, onDismiss = { menuOpen = false })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowScope.RoomRowContent(
    room: ChatRoom,
    title: String,
    leading: RowLeading,
    inVoice: Int,
) {
    // Ticks, so the "5m" on this row becomes "3h" while somebody watches it.
    // The row itself will not recompose on its own — a quiet channel returns an
    // identical ChatRoom and StateFlow drops the duplicate.
    val now = rememberNow()
    // Silenced is the only level that changes how a row LOOKS — see isSilenced.
    val silenced = isSilenced(room.notifyLevel)
    val unread = room.unreadCount > 0 && !silenced
    // A DM is addressed to you by definition, so counting would badge every DM
    // forever — and a mark that is always on is not a mark. The row already
    // carries a person's name and face.
    val mentions = if (room.kind == "dm" || silenced) 0 else room.mentionCount
    // The pip stays at the rail's edge even for an indented row, so the column
    // of "something happened here" marks reads as one list rather than a stagger.
    UnreadPip(unread)
    RoomLeading(leading)
    Column(modifier = Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal,
                // CONTRAST, not brightness: a quiet room recedes toward the
                // surface it sits on, which is darker in one theme and lighter
                // in the other. A literal colour here would make every read
                // room the loud one in light mode.
                color = if (unread) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = relativeTime(room.lastMessage?.createdAt ?: room.updatedAt, now),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Preview lines belong to PEOPLE. What somebody last said to you is
        // usually the whole reason you look; the last line of a forty-message
        // channel is a fragment out of context, and one under every channel is
        // most of why this list was so tall.
        if (room.kind == "dm") {
            Text(
                text = lastMessagePreview(room.lastMessage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    // What the row wears on its right-hand end, ranked in one place — see
    // RoomRowMarks.kt for why that order is the order.
    RoomRowMarks(inVoice = inVoice, silenced = silenced, mentions = mentions)
}

/**
 * Promoted, at the head of the list.
 *
 * A row rather than a destination hidden in the drawer, because this is where
 * people look — and deliberately NOT a channel row: no hash, its own glyph, and
 * the accent, so it reads as a different kind of thing sitting above the rooms
 * rather than the first of them.
 */
@Composable
private fun PromotedRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(ROW_GLYPH),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Promoted",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Conversations worth a wider look",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    HorizontalDivider()
}

/** The name over a run of rows — the community's own, above its own channels.
 *  A space gets its own heading in SpaceBlock.kt instead, because a space can be
 *  shut and has a picture; this one is a label and nothing else. */
@Composable
private fun SectionHeading(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

// The pip, the badge and the voice mark live in RoomRowMarks.kt — same package,
// their own file, because what a row SAYS is a separate question from how the
// list is built.

internal val ROW_SLOT = 44.dp
private val ROW_MIN_HEIGHT = 48.dp
private val ROW_GLYPH = 20.dp

@Composable
internal fun RoomMenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick)
}

/** The + button that offers starting a DM or a group room. */

/** Per-room action callbacks for the list's long-press sheet (RoomOptionsSheet.kt). */
@Immutable
class RoomActions(
    val onPin: (ChatRoom) -> Unit,
    val onNotifyLevel: (ChatRoom, String) -> Unit,
    val onLeave: (ChatRoom) -> Unit,
    val onMoveUp: (ChatRoom) -> Unit,
    val onMoveDown: (ChatRoom) -> Unit,
    val onOpenGroup: (groupId: String) -> Unit,
)

/**
 * A row's one leading slot: a person, or a place.
 *
 * A FACE means a person, and nothing but a person gets one. Where that person
 * has no picture, a single figure — not a pair. A `kind: "dm"` room ALWAYS holds
 * exactly two people: the create path adds two members and nothing can add a
 * third (the admin add-member route refuses anything that is not `standing`).
 * A conversation with several people is a NAMED standing room, which is a place
 * and wears the tag.
 *
 * Never the room's INITIAL: a channel wearing a letter for a face reads as a
 * person with a very short name.
 */
@Composable
internal fun RoomAvatar(url: String?, isPerson: Boolean) {
    Box(
        modifier = Modifier
            .size(ROW_SLOT)
            .clip(CircleShape)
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
            Icon(
                imageVector = if (isPerson) Icons.Outlined.Person else Icons.Outlined.Tag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ROW_GLYPH),
            )
        }
    }
}

// Past this, the exact number stops being information and starts being noise —
// the answer is "a lot", and the row has a width to keep.
