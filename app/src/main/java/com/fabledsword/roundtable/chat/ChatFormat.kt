package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.util.coverSpoilers
import com.fabledsword.roundtable.util.flattenLinkCards
import com.fabledsword.roundtable.util.htmlToPlainText
import com.fabledsword.roundtable.util.inlineImageSrcs
import com.fabledsword.roundtable.util.stripInlineText
import kotlinx.datetime.Instant

/** A room's display title: its [name] for standing rooms, else the other DM
 *  members' names (self excluded). */
fun roomTitle(room: ChatRoom, selfId: String?, qualified: Boolean = true): String {
    // A channel inside a space is qualified by it: several spaces will each have
    // a `general`, and a FLAT list of identical rows is unusable — which is what
    // the room list was when this was written.
    //
    // [qualified] = false for somewhere the space is already named on screen. In
    // the room list a channel now sits nested under its space's own heading, so
    // the suffix repeats it on every row: "general · Book Club", under "Book
    // Club". Anywhere the rooms are listed flat — the
    // forward sheet — it stays on, because there it is the only thing telling
    // two `general`s apart.
    if (!room.name.isNullOrBlank()) {
        val space = room.groupName
        return if (!qualified || space.isNullOrBlank()) room.name else "${room.name} · $space"
    }
    val others = room.members
        .filter { it.id != selfId }
        .joinToString(", ") { it.displayName.ifBlank { "@${it.handle}" } }
    return others.ifBlank { "Direct message" }
}

/** One-line preview of a room's latest message for the list. */
fun lastMessagePreview(message: ChatMessage?): String {
    if (message == null) return "No messages yet"
    return when {
        message.removed -> "Message deleted"
        // Strip the <img> first: HtmlCompat flattens it to a stray glyph, and
        // "📷" reads better than an unrenderable box in the room list.
        // Covered content never reaches the room list: a preview is the one
        // place nobody chose to look, so it says "spoiler" and nothing more.
        // A link card has no room to be drawn on one line, but stripping it
        // outright would preview a message that IS a shared link as empty. Its
        // title is what a person would say the message was.
        else -> htmlToPlainText(flattenLinkCards(coverSpoilers(stripInlineText(message.bodyHtml))))
            .ifBlank { if (inlineImageSrcs(message.bodyHtml).isEmpty()) "…" else "📷 Image" }
    }
}

/**
 * The people you talk to, most recent first.
 *
 * Recency is right for a PERSON and wrong for a place: a conversation with
 * somebody has no fixed home in a list, so the one who just spoke is the one you
 * want. Unread lifts above that — a reply you have not read is the strongest
 * form of "recent". Pins win over both: somebody's own arrangement beats any
 * rule the app would apply.
 */
private val PEOPLE_ORDER = compareByDescending<ChatRoom> { it.pinned }
    .thenBy { it.pinOrder ?: Int.MAX_VALUE }
    .thenByDescending { !isSilenced(it.notifyLevel) && it.unreadCount > 0 }
    .thenByDescending { it.lastMessage?.createdAt ?: it.updatedAt }

/**
 * The channels, in an order that does not change.
 *
 * A place that moves is not a place. Ordered by recency, a channel would be
 * somewhere different every time you looked, so nobody could point at one
 * without reading first. Being able to do that without reading is most of what
 * makes a list feel calm.
 *
 * `position` is that order, and it is one somebody CHOSE: an admin arranges the
 * community's channels and a space's owner arranges its own, and every member
 * sees the result.
 *
 * Name breaks the tie, and not only for tidiness: each space numbers its
 * channels from 1, so two rooms in different spaces routinely share a position.
 * [roomSections] draws them under separate headings, so the tiebreak only ever
 * decides between two rooms whose orders were never comparable — and it keeps a
 * payload from a server that predates the column (every position 0) sorting
 * exactly as it used to.
 */
private val PLACE_ORDER = compareByDescending<ChatRoom> { it.pinned }
    .thenBy { it.pinOrder ?: Int.MAX_VALUE }
    .thenBy { it.position }
    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() }

/** Rooms ordered for the list: people by their rule, places by theirs.
 *
 *  One list rather than two because [roomSections] is what splits them apart for
 *  display; all this has to guarantee is that each kind arrives already in its
 *  own order. */
fun sortRooms(rooms: List<ChatRoom>): List<ChatRoom> {
    val (people, places) = rooms.partition { it.kind == "dm" }
    return people.sortedWith(PEOPLE_ORDER) + places.sortedWith(PLACE_ORDER)
}

/** Total unread across rooms, excluding silenced ones (drives the tab badge). */
fun totalUnread(rooms: List<ChatRoom>): Int =
    rooms.filterNot { isSilenced(it.notifyLevel) }.sumOf { it.unreadCount }

/** The "Seen" caption for the viewer's latest message: "Seen" in a DM, "Seen by N"
 *  in a standing room, or null if nobody else has read up to it yet. A member has
 *  seen it when their read marker is at or past the message's timestamp (web parity). */
fun seenLabel(
    room: ChatRoom?,
    messages: List<ChatMessage>,
    receipts: Map<String, String>,
    selfId: String?,
): String? {
    // Parse an ISO-8601 instant (offset or Z, optional fractional seconds), or null.
    val parseTs = { iso: String -> runCatching { Instant.parse(iso) }.getOrNull() }
    val mine = messages.firstOrNull { !it.removed && it.author?.id == selfId }
    val sentAt = mine?.createdAt?.let(parseTs)
    val seenBy = if (room == null || sentAt == null) {
        0
    } else {
        room.members.count { member ->
            member.id != selfId && (receipts[member.id]?.let(parseTs)?.let { it >= sentAt } == true)
        }
    }
    return when {
        seenBy == 0 -> null
        room?.kind == "dm" -> "Seen"
        else -> "Seen by $seenBy"
    }
}

/** The typing caption for a room from the display names currently typing, or null. */
fun typingLabelFrom(names: List<String>): String? = when {
    names.isEmpty() -> null
    names.size == 1 -> "${names[0]} is typing…"
    else -> "Several people are typing…"
}

/** Fold a realtime event into the room list: a new message bumps the room to the top
 *  with a refreshed preview (and accrues unread when it's from someone else); edits and
 *  deletes refresh the preview in place. Returns null when the event targets a room not
 *  in [rooms] (the caller should reload), or [rooms] unchanged for events we don't fold. */
fun applyRealtime(rooms: List<ChatRoom>, event: RealtimeEvent, selfId: String?): List<ChatRoom>? =
    when (event) {
        is RealtimeEvent.MessageNew -> bumpForNew(rooms, event, selfId)
        is RealtimeEvent.MessageEdited -> refreshPreview(rooms, event.message)
        is RealtimeEvent.MessageDeleted -> markPreviewRemoved(rooms, event.roomId, event.messageId)
        // The nudge carries no state to fold — null hands every consumer the
        // same answer: fetch the authoritative list.
        is RealtimeEvent.RoomRefresh -> null
        else -> rooms
    }

private fun bumpForNew(rooms: List<ChatRoom>, event: RealtimeEvent.MessageNew, selfId: String?): List<ChatRoom>? {
    val room = rooms.firstOrNull { it.id == event.roomId } ?: return null
    val fromOther = event.message.author?.id != selfId
    val bumped = room.copy(
        lastMessage = event.message,
        unreadCount = if (fromOther) room.unreadCount + 1 else room.unreadCount,
    )
    return sortRooms(listOf(bumped) + rooms.filterNot { it.id == room.id })
}

private fun refreshPreview(rooms: List<ChatRoom>, message: ChatMessage): List<ChatRoom> =
    rooms.map { if (it.lastMessage?.id == message.id) it.copy(lastMessage = message) else it }

private fun markPreviewRemoved(rooms: List<ChatRoom>, roomId: String, messageId: String): List<ChatRoom> =
    rooms.map { room ->
        val last = room.lastMessage
        if (room.id == roomId && last != null && last.id == messageId) {
            room.copy(lastMessage = last.copy(removed = true))
        } else {
            room
        }
    }
