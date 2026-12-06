package com.fabledsword.roundtable.notifications

import com.fabledsword.roundtable.chat.ConversationsFrame
import com.fabledsword.roundtable.chat.NotificationFrame
import com.fabledsword.roundtable.chat.parseConversationsFrame
import com.fabledsword.roundtable.chat.parseNotificationFrame
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.NotificationItem
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * What a delivered notification says in the shade, and what counts as a nudge.
 *
 * Both matter more than usual: this is the only path by which anything reaches a
 * member with the app closed, and there is no in-app screen where a mistake in
 * it would be obvious.
 */
class NotificationTextTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun item(kind: String, actor: String?) = NotificationItem(
        id = "n1",
        kind = kind,
        actor = actor?.let { Author(id = "u1", displayName = it, handle = "h") },
    )

    @Test
    fun `names the actor`() {
        assertEquals("Alice mentioned you", notificationSummary(item("mention", "Alice")))
    }

    // The row has no actor for an actorless kind, and none if the account has
    // gone. Neither should produce "null mentioned you".
    @Test
    fun `falls back to Someone rather than a hole`() {
        assertEquals("Someone mentioned you", notificationSummary(item("mention", null)))
        assertEquals("Someone mentioned you", notificationSummary(item("mention", " ")))
    }

    // `achievement` carries no %s, so formatting it with a name leaves it alone.
    // That property is what lets the phrase table stay a plain lookup with no
    // special case — if it ever gains a %s, this test says so.
    @Test
    fun `an actorless kind reads as a whole sentence`() {
        assertEquals("You earned a new badge 🏅", notificationSummary(item("achievement", null)))
        assertEquals("You earned a new badge 🏅", notificationSummary(item("achievement", "Alice")))
    }

    // Server kinds outlive app releases. An unknown one must still say something
    // true rather than render blank or crash on a missing format argument.
    @Test
    fun `an unknown kind degrades`() {
        assertEquals("Someone sent you a notification", notificationSummary(item("kind_from_2027", null)))
    }

    // The frame is a nudge with no content — that is the whole design, since a
    // frame carrying text could not be de-duplicated against the catch-up read.
    @Test
    fun `recognises a nudge`() {
        assertSame(NotificationFrame, parseNotificationFrame(json, """{"type":"notification"}"""))
    }

    // The socket carries chat, voice and presence traffic too.
    @Test
    fun `ignores every other frame`() {
        assertNull(parseNotificationFrame(json, """{"type":"typing","room_id":"r","user_id":"u"}"""))
        assertNull(parseNotificationFrame(json, """{"type":"message"}"""))
        assertNull(parseNotificationFrame(json, "not json"))
    }

    // Messages have a nudge of their own, which re-reads the conversation list
    // rather than the bell. Each parser takes only its own type, or a message
    // nudge would re-read the bell and the shade would never change.
    @Test
    fun `a conversations nudge is its own frame`() {
        val nudge = """{"type":"conversations"}"""
        assertSame(ConversationsFrame, parseConversationsFrame(json, nudge))
        assertNull(parseNotificationFrame(json, nudge))
        assertNull(parseConversationsFrame(json, """{"type":"notification"}"""))
        assertNull(parseConversationsFrame(json, """{"type":["conversations"]}"""))
    }

    // The five kinds that shipped with no phrase and rendered the fallback for a
    // day. Asserted individually rather than as a set, because
    // what made this invisible is that the fallback is a real sentence: a
    // missing phrase reads as a deliberate one, and only naming the expected
    // words catches it coming back.
    @Test
    fun `the kinds that shipped without a phrase say what happened`() {
        assertEquals("Ada gave you a new role", notificationSummary(item("role_granted", "Ada")))
        assertEquals(
            "Ada removed one of your roles",
            notificationSummary(item("role_revoked", "Ada")),
        )
        assertEquals(
            "Ada added you to a conversation",
            notificationSummary(item("room_added", "Ada")),
        )
        assertEquals(
            "Odile made you the owner of a space",
            notificationSummary(item("group_owner_granted", "Odile")),
        )
        assertEquals(
            "Ada moved your space to a new owner",
            notificationSummary(item("group_owner_revoked", "Ada")),
        )
    }

    // The bug this file could not have caught before: every one of the five
    // above returned the fallback, and the fallback is indistinguishable from a
    // phrase somebody chose. This asserts the DIFFERENCE rather than the words.
    @Test
    fun `a known kind never renders as the unknown-kind fallback`() {
        val fallback = notificationPhrase("kind_from_2027")
        val known = listOf(
            "role_granted", "role_revoked", "room_added",
            "group_owner_granted", "group_owner_revoked", "pledge_granted", "pledge_lapsed",
        )
        known.forEach { kind ->
            assertNotEquals(fallback, notificationPhrase(kind), "$kind has no phrase of its own")
        }
    }

    // With message text hidden (Settings → Privacy), this line is all a
    // conversation says, and the lock screen's stand-in says the same.
    @Test
    fun `hidden text says how many, never what`() {
        assertEquals("New message", unreadLine(1))
        assertEquals("3 new messages", unreadLine(3))
    }

    @Test
    fun `a reaction names who, not which emoji`() {
        // The shade gets one line. WHICH emoji is a detail you get by following
        // it; WHO reacted is what decides whether you bother.
        assertEquals("Boris reacted to what you wrote", notificationSummary(item("reaction", "Boris")))
    }
}
