package com.fabledsword.roundtable.ui.chat

import com.fabledsword.roundtable.chat.isSilenced
import com.fabledsword.roundtable.models.wire.ChatRoom

/** A space and the channels it holds, as the room list draws them. */
data class SpaceSection(
    val id: String,
    val name: String,
    /** Its picture, or null — in which case the heading draws the initial. */
    val avatarPath: String?,
    val rooms: List<ChatRoom>,
    /** Unread across this space's UNMUTED channels — what the heading reports
     *  when the section is shut. */
    val unread: Int,
    /** Of those, how many named this member. The heading shows a NUMBER only
     *  for these and a plain mark otherwise — the same ranking the rows use, so
     *  a shut section can hide a conversation but never hides that one of them
     *  was for you. */
    val mentions: Int,
)

/**
 * The room list in three parts, because it holds two kinds of thing.
 *
 * [people] are DMs — a person, a face, and the last thing they said.
 * [communityChannels] and the channels inside [spaces] are places — a name, and
 * whatever it belongs to. Separate lists, so each gets a heading of its own
 * rather than being told apart by a small `#`.
 */
data class RoomSections(
    val people: List<ChatRoom> = emptyList(),
    val communityChannels: List<ChatRoom> = emptyList(),
    val spaces: List<SpaceSection> = emptyList(),
)

/**
 * Split an already-sorted room list into the main space and its spaces.
 *
 * Membership is of the SPACE, so joining one drops every channel it holds into
 * this list at once. Flat, a four-channel space read as four unrelated
 * conversations with the same names as everyone else's; grouped, the space is
 * the thing you scan and the channels are its contents.
 *
 * Takes the list in its existing order and preserves it, so a space inherits
 * its channels' ranking for free: the one holding the most recently active (or
 * unread) channel comes first, and its channels stay ranked inside it. Sorting
 * again here would be a second opinion about relevance, competing with the one
 * the list already has.
 */
fun roomSections(rooms: List<ChatRoom>): RoomSections {
    val people = mutableListOf<ChatRoom>()
    val communityChannels = mutableListOf<ChatRoom>()
    val byId = LinkedHashMap<String, MutableList<ChatRoom>>()
    val names = mutableMapOf<String, String>()
    // First non-null wins: every channel in a space carries the same picture, and
    // a space that has none simply never populates a key here.
    val avatars = mutableMapOf<String, String>()
    for (room in rooms) {
        val groupId = room.groupId
        if (groupId == null) {
            if (room.kind == "dm") people += room else communityChannels += room
        } else {
            byId.getOrPut(groupId) { mutableListOf() } += room
            names.putIfAbsent(groupId, room.groupName ?: "Space")
            room.groupAvatarPath?.let { avatars.putIfAbsent(groupId, it) }
        }
    }
    return RoomSections(
        people = people,
        communityChannels = communityChannels,
        // Sorted by NAME — and now for its OWN reason, not the channels'. They
        // sort by `position` since 2922; a SPACE has no such column, because
        // nobody owns the arrangement of everyone's spaces the way an admin owns
        // the community's channels and an owner owns their space's. The shared
        // half of the argument still holds: a space that reorders itself when
        // somebody speaks is a space you have to read the list to find, and what
        // is happening inside one is already carried by the pip and the count on
        // its heading.
        spaces = byId.map { (id, channels) ->
            SpaceSection(
                id = id,
                name = names[id] ?: "Space",
                avatarPath = avatars[id],
                rooms = channels,
                // A silenced channel does not count toward its space's marker.
                // Mute means "stop telling me about this", and a badge on the
                // heading is telling you about it one level removed — which is
                // exactly how a mute leaks.
                unread = channels.filterNot { isSilenced(it.notifyLevel) }.sumOf { it.unreadCount },
                mentions = channels.filterNot { isSilenced(it.notifyLevel) }.sumOf { it.mentionCount },
            )
        }.sortedBy { it.name.lowercase() },
    )
}

/**
 * The space's one channel, when that channel only repeats the space's name.
 *
 * A space with a single channel called what the space is called drew the name
 * twice — once on the heading, once on the row under it — with a tile and a
 * chevron that opened and shut a list of one.
 * There is nothing nested to show, so the list draws one row: the
 * space's picture, its name, and the channel's own time and marks.
 *
 * Only an exact echo folds. A lone channel with a name of its own ("plans")
 * still says something the heading does not, so it keeps its row.
 */
fun SpaceSection.loneEcho(): ChatRoom? =
    rooms.singleOrNull()?.takeIf { it.name?.trim().equals(name.trim(), ignoreCase = true) }
