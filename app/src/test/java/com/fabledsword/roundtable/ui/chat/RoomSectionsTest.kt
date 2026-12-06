package com.fabledsword.roundtable.ui.chat

import com.fabledsword.roundtable.chat.NotifyLevel
import com.fabledsword.roundtable.models.wire.ChatRoom
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/** How a flat room list becomes the three things the rail draws: the people you
 *  talk to, the community's own channels, and one section per space. */
class RoomSectionsTest {

    private fun room(
        id: String,
        group: String? = null,
        groupName: String? = null,
        unread: Int = 0,
        mentions: Int = 0,
        notifyLevel: String = NotifyLevel.MENTIONS,
        kind: String = "standing",
    ) = ChatRoom(
        id = id,
        kind = kind,
        name = id,
        groupId = group,
        groupName = groupName,
        unreadCount = unread,
        mentionCount = mentions,
        notifyLevel = notifyLevel,
    )

    private fun dm(id: String) = room(id, kind = "dm")

    @Test
    fun `a person and a place are different sections, not one list`() {
        // The whole point of the split: a DM and a channel are not one list
        // told apart by a small `#`.
        val sections = roomSections(listOf(dm("ana"), room("general")))
        assertEquals(listOf("ana"), sections.people.map { it.id })
        assertEquals(listOf("general"), sections.communityChannels.map { it.id })
        assertEquals(emptyList<SpaceSection>(), sections.spaces)
    }

    @Test
    fun `a space gathers its channels and keeps the list's order`() {
        val sections = roomSections(
            listOf(
                room("plans", group = "g1", groupName = "The Homies"),
                room("dm"),
                room("kitchen", group = "g1", groupName = "The Homies"),
            ),
        )
        assertEquals(listOf("dm"), sections.communityChannels.map { it.id })
        assertEquals(1, sections.spaces.size)
        // `roomSections` preserves the order it is GIVEN inside a space — the
        // ordering itself is sortRooms' job, upstream.
        assertEquals("The Homies", sections.spaces[0].name)
        assertEquals(listOf("plans", "kitchen"), sections.spaces[0].rooms.map { it.id })
    }

    @Test
    fun `spaces sit in a fixed order, whatever happened in them last`() {
        // Deliberately NOT "the space with the newest message first", which is
        // what this asserted before. A space that reorders itself when somebody
        // speaks is a space you have to read the rail to find; the pip and the
        // count on its heading are what say something happened in there, so
        // position does not have to say it too.
        val sections = roomSections(
            listOf(
                room("b1", group = "g2", groupName = "Second"),
                room("a1", group = "g1", groupName = "First"),
                room("b2", group = "g2", groupName = "Second"),
            ),
        )
        assertEquals(listOf("First", "Second"), sections.spaces.map { it.name })
    }

    @Test
    fun `a space's marker counts its unread channels`() {
        val sections = roomSections(
            listOf(
                room("plans", group = "g1", groupName = "Homies", unread = 3),
                room("kitchen", group = "g1", groupName = "Homies", unread = 4),
            ),
        )
        assertEquals(7, sections.spaces[0].unread)
    }

    @Test
    fun `a silenced channel does not put a marker on its space`() {
        // Otherwise mute leaks one level up: silenced in the row, shouting in
        // the heading.
        val sections = roomSections(
            listOf(
                room("noisy", group = "g1", groupName = "Homies", unread = 12, notifyLevel = NotifyLevel.NONE),
                room("quiet", group = "g1", groupName = "Homies", unread = 0),
            ),
        )
        assertEquals(0, sections.spaces[0].unread)
    }

    @Test
    fun `a space reports the mentions buried inside it separately from its unread`() {
        // The whole reason a shut section is safe to leave shut: it can hide a
        // conversation, but it must not hide that one of them was for you.
        val sections = roomSections(
            listOf(
                room("plans", group = "g1", groupName = "Homies", unread = 30),
                room("kitchen", group = "g1", groupName = "Homies", unread = 2, mentions = 2),
            ),
        )
        assertEquals(32, sections.spaces[0].unread)
        assertEquals(2, sections.spaces[0].mentions)
    }

    @Test
    fun `a silenced channel's mentions stay off its space's heading too`() {
        // The row's own badge is suppressed for a silenced room; rolling it up
        // would put it back one level higher, which is the same leak.
        val sections = roomSections(
            listOf(
                room(
                    "noisy",
                    group = "g1",
                    groupName = "Homies",
                    unread = 9,
                    mentions = 4,
                    notifyLevel = NotifyLevel.NONE,
                ),
                room("quiet", group = "g1", groupName = "Homies", unread = 1, mentions = 1),
            ),
        )
        assertEquals(1, sections.spaces[0].mentions)
    }

    @Test
    fun `a space whose one channel only repeats its name folds into one row`() {
        val echo = roomSections(listOf(room("the homies ", group = "g1", groupName = "The Homies")))
        assertEquals("the homies ", echo.spaces[0].loneEcho()?.id)
        // A lone channel with a name of its own still says something.
        val named = roomSections(listOf(room("plans", group = "g1", groupName = "The Homies")))
        assertEquals(null, named.spaces[0].loneEcho())
        // Two channels are a list, whatever they are called.
        val two = roomSections(
            listOf(
                room("The Homies", group = "g1", groupName = "The Homies"),
                room("plans", group = "g1", groupName = "The Homies"),
            ),
        )
        assertEquals(null, two.spaces[0].loneEcho())
    }
}
