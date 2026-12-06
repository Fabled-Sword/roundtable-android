package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatFormatTest {
    private fun author(id: String, name: String = id) = Author(id = id, displayName = name)

    private fun msg(id: String, room: String, authorId: String?, at: String, removed: Boolean = false) =
        ChatMessage(
            id = id,
            roomId = room,
            createdAt = at,
            author = authorId?.let { author(it) },
            removed = removed,
        )

    @Test
    fun `typing label reads naturally for zero, one, and many`() {
        assertNull(typingLabelFrom(emptyList()))
        assertEquals("Alice is typing…", typingLabelFrom(listOf("Alice")))
        assertEquals("Several people are typing…", typingLabelFrom(listOf("Alice", "Bob")))
    }

    // `lastOwnMessageId` moved to OwnMessages.kt when ↑ began asking the same
    // question; its tests went with it (OwnMessagesTest).

    @Test
    fun `seen label is Seen in a dm once the peer has read up to my message`() {
        val room = ChatRoom(id = "r", kind = "dm", members = listOf(author("me"), author("peer")))
        val messages = listOf(msg("m1", "r", "me", "2026-01-01T00:02:00Z"))
        assertEquals(
            "Seen",
            seenLabel(room, messages, receipts = mapOf("peer" to "2026-01-01T00:03:00Z"), selfId = "me"),
        )
        assertNull(
            seenLabel(room, messages, receipts = mapOf("peer" to "2026-01-01T00:01:00Z"), selfId = "me"),
        )
    }

    @Test
    fun `seen label counts readers in a standing room and needs an own message`() {
        val room = ChatRoom(
            id = "r",
            kind = "standing",
            name = "Town square",
            members = listOf(author("me"), author("a"), author("b"), author("c")),
        )
        val messages = listOf(msg("m1", "r", "me", "2026-01-01T00:02:00Z"))
        val receipts = mapOf(
            "a" to "2026-01-01T00:03:00Z",
            "b" to "2026-01-01T00:05:00Z",
            "c" to "2026-01-01T00:01:00Z", // read before my message — doesn't count
        )
        assertEquals("Seen by 2", seenLabel(room, messages, receipts, selfId = "me"))
        // No message of mine to anchor on.
        val theirs = listOf(msg("m0", "r", "a", "2026-01-01T00:02:00Z"))
        assertNull(seenLabel(room, theirs, receipts, selfId = "me"))
    }

    @Test
    fun `a new message from another accrues unread and refreshes the preview`() {
        val rooms = listOf(
            ChatRoom(id = "r1", kind = "dm", updatedAt = "2026-01-01T00:00:00Z", unreadCount = 0),
            ChatRoom(id = "r2", kind = "dm", updatedAt = "2026-01-01T00:01:00Z", unreadCount = 3),
        )
        val event = RealtimeEvent.MessageNew("r1", msg("m9", "r1", "other", "2026-01-01T01:00:00Z"))
        val next = applyRealtime(rooms, event, selfId = "me")!!
        val bumped = next.first { it.id == "r1" }
        assertEquals(1, bumped.unreadCount)
        assertEquals("m9", bumped.lastMessage?.id)
    }

    @Test
    fun `a person moves to the front when they speak`() {
        val rooms = listOf(
            ChatRoom(id = "ana", kind = "dm", updatedAt = "2026-01-01T00:00:00Z"),
            ChatRoom(id = "boris", kind = "dm", updatedAt = "2026-01-01T09:00:00Z"),
        )
        val event = RealtimeEvent.MessageNew("ana", msg("m9", "ana", "other", "2026-01-02T00:00:00Z"))
        val next = applyRealtime(rooms, event, selfId = "me")!!
        assertEquals("ana", next.first().id)
    }

    @Test
    fun `a channel stays where it is when somebody speaks in it`() {
        // The rule this list is built on: a place that moves is not a place. The
        // pip on the row is what says something happened — position is not, or
        // nobody could ever point at a channel without reading the list first.
        val rooms = listOf(
            ChatRoom(id = "r1", name = "announcements", updatedAt = "2026-01-01T00:00:00Z"),
            ChatRoom(id = "r2", name = "general", updatedAt = "2026-01-01T00:01:00Z"),
        )
        val event = RealtimeEvent.MessageNew("r2", msg("m9", "r2", "other", "2026-01-02T00:00:00Z"))
        val next = applyRealtime(rooms, event, selfId = "me")!!
        assertEquals(listOf("announcements", "general"), next.map { it.name })
        assertEquals(1, next.first { it.id == "r2" }.unreadCount)
    }

    @Test
    fun `people come before places, each in its own order`() {
        val next = sortRooms(
            listOf(
                ChatRoom(id = "zed", name = "zebra"),
                ChatRoom(id = "ana", kind = "dm", updatedAt = "2026-01-01T00:00:00Z"),
                ChatRoom(id = "abe", name = "alpha"),
                ChatRoom(id = "bo", kind = "dm", updatedAt = "2026-01-02T00:00:00Z"),
            ),
        )
        assertEquals(listOf("bo", "ana", "abe", "zed"), next.map { it.id })
    }

    // ── the arrangement somebody chose ───────────────────────────────────

    @Test
    fun `channels sort by the position an admin gave them, not by name`() {
        // The whole point of the column. A wrong answer here renders a
        // perfectly ordinary-looking list, which is why it is asserted rather
        // than eyeballed.
        val next = sortRooms(
            listOf(
                ChatRoom(id = "a", name = "alpha", position = 3),
                ChatRoom(id = "z", name = "zebra", position = 1),
                ChatRoom(id = "m", name = "mike", position = 2),
            ),
        )
        assertEquals(listOf("zebra", "mike", "alpha"), next.map { it.name })
    }

    @Test
    fun `name breaks a tie between two spaces that each number from one`() {
        // Each space numbers its channels from 1, so a shared position is
        // routine rather than exceptional — roomSections draws these under
        // separate headings, so the tiebreak only ever decides between two
        // rooms whose orders were never comparable.
        val next = sortRooms(
            listOf(
                ChatRoom(id = "b", name = "beta", groupId = "g2", position = 1),
                ChatRoom(id = "a", name = "alpha", groupId = "g1", position = 1),
            ),
        )
        assertEquals(listOf("alpha", "beta"), next.map { it.name })
    }

    @Test
    fun `a pin still beats the arrangement`() {
        // Somebody's own arrangement beats any rule the app would apply — the
        // rule position expresses included.
        val next = sortRooms(
            listOf(
                ChatRoom(id = "first", name = "alpha", position = 1),
                ChatRoom(id = "mine", name = "zebra", position = 9, pinned = true),
            ),
        )
        assertEquals(listOf("mine", "first"), next.map { it.id })
    }

    @Test
    fun `a server that predates the column sorts exactly as it used to`() {
        // position defaults to 0 rather than being nullable, so an old payload
        // leaves every room equal and falls through to the name it always used.
        val next = sortRooms(
            listOf(ChatRoom(id = "z", name = "zebra"), ChatRoom(id = "a", name = "alpha")),
        )
        assertEquals(listOf("alpha", "zebra"), next.map { it.name })
    }

    @Test
    fun `my own new message bumps the room but does not accrue unread`() {
        val rooms = listOf(ChatRoom(id = "r1", unreadCount = 0))
        val event = RealtimeEvent.MessageNew("r1", msg("m9", "r1", "me", "2026-01-01T01:00:00Z"))
        val next = applyRealtime(rooms, event, selfId = "me")!!
        assertEquals(0, next.first().unreadCount)
    }

    @Test
    fun `a message for an unknown room signals a reload, and folded-out events pass through`() {
        val rooms = listOf(ChatRoom(id = "r1"))
        val unknown = RealtimeEvent.MessageNew("rX", msg("m9", "rX", "other", "2026-01-01T01:00:00Z"))
        assertNull(applyRealtime(rooms, unknown, selfId = "me"))
        // Typing/read aren't folded into the list — same rooms come back.
        assertEquals(rooms, applyRealtime(rooms, RealtimeEvent.Typing("r1", "other"), selfId = "me"))
        // A room_refresh nudge carries nothing to fold — always a reload,
        // even for a room already in the list.
        assertNull(applyRealtime(rooms, RealtimeEvent.RoomRefresh("r1"), selfId = "me"))
    }

    @Test
    fun `deleting the latest message flips its room preview to removed`() {
        val rooms = listOf(
            ChatRoom(id = "r1", lastMessage = msg("m9", "r1", "other", "2026-01-01T01:00:00Z")),
        )
        val next = applyRealtime(rooms, RealtimeEvent.MessageDeleted("r1", "m9"), selfId = "me")!!
        assertEquals(true, next.first().lastMessage?.removed)
    }

    @Test
    fun `a channel in a space is qualified by it — except where the space is already named`() {
        val room = ChatRoom(id = "r", kind = "standing", name = "general", groupName = "Book Club")
        // A flat list (the forward sheet) needs it: two spaces both have a general.
        assertEquals("general · Book Club", roomTitle(room, "me"))
        // Nested under the space's own heading, it is the echo — the heading
        // above the row already says Book Club.
        assertEquals("general", roomTitle(room, "me", qualified = false))
    }

    @Test
    fun `a channel outside any space is never qualified either way`() {
        val room = ChatRoom(id = "r", kind = "standing", name = "announcements")
        assertEquals("announcements", roomTitle(room, "me"))
        assertEquals("announcements", roomTitle(room, "me", qualified = false))
    }
}
