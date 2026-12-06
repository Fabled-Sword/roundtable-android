package com.fabledsword.roundtable.notifications

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.NotificationBadge
import com.fabledsword.roundtable.models.wire.NotificationContext
import com.fabledsword.roundtable.models.wire.NotificationItem
import com.fabledsword.roundtable.models.wire.NotificationSpace
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotificationLinkTest {
    @Test
    fun `summary names the actor by kind, falling back for unknown kinds`() {
        val item = NotificationItem(id = "n1", kind = "reply", actor = Author(id = "u", displayName = "Ada"))
        assertEquals("Ada replied to you", notificationSummary(item))
        assertEquals("Someone sent you a notification", notificationSummary(NotificationItem(id = "n2", kind = "x")))
    }

    @Test
    fun `an achievement summary is actorless`() {
        val item = NotificationItem(id = "n3", kind = "achievement")
        assertEquals("You earned a new badge 🏅", notificationSummary(item))
    }

    @Test
    fun `a level-up summary is actorless`() {
        val item = NotificationItem(id = "n4", kind = "level_up")
        assertEquals("You reached a new level ⭐", notificationSummary(item))
    }

    @Test
    fun `a gold star names who gave it`() {
        val item = NotificationItem(id = "n5", kind = "gold_star", actor = Author(id = "a", displayName = "Rowan"))
        assertEquals("Rowan gave you a gold star 🌟", notificationSummary(item))
    }

    @Test
    fun `a post link yields a Post target`() {
        assertEquals(NotificationTarget.Post("abc-123"), notificationTarget("/posts/abc-123"))
    }

    @Test
    fun `a comment link yields the post id before the anchor`() {
        assertEquals(NotificationTarget.Post("p1"), notificationTarget("/posts/p1#comment-c9"))
    }

    @Test
    fun `a reply link yields the post and the reply to scroll to`() {
        assertEquals(NotificationTarget.Post("p1", "m7"), notificationTarget("/posts/p1?m=m7"))
    }

    @Test
    fun `a group link yields a Group target`() {
        assertEquals(NotificationTarget.Group("g1"), notificationTarget("/groups/g1"))
    }

    @Test
    fun `a chat link yields the room and the message it was about`() {
        // The message is the point of a mention: without it the tap lands at the
        // bottom of a busy channel and the member goes hunting.
        assertEquals(
            NotificationTarget.Room("r1", "m9"),
            notificationTarget("/rooms/r1?m=m9"),
        )
    }

    @Test
    fun `a chat link without a message still opens the room`() {
        assertEquals(NotificationTarget.Room("r1", null), notificationTarget("/rooms/r1"))
    }

    @Test
    fun `profile, settings and moderation links open their screens`() {
        // A badge notification opens the profile that shows the badge.
        assertEquals(NotificationTarget.OwnProfile, notificationTarget("/profile"))
        assertEquals(NotificationTarget.OwnProfile, notificationTarget("/profile?bucket=tagged"))
        assertEquals(NotificationTarget.Settings, notificationTarget("/settings"))
        assertEquals(NotificationTarget.Moderation, notificationTarget("/admin?tab=reports"))
    }

    @Test
    fun `unknown links and null resolve to nothing`() {
        assertNull(notificationTarget("/profiles/elsewhere"))
        assertNull(notificationTarget(null))
    }

    @Test
    fun `a badge notification names the badge`() {
        val badge = NotificationBadge(name = "Novel", icon = "📚", description = "Wrote 100,000 characters")
        val item = NotificationItem(id = "n6", kind = "achievement", context = NotificationContext(badge = badge))
        assertEquals("📚 Novel — Wrote 100,000 characters", notificationDetail(item))
    }

    @Test
    fun `a level notification says the level held now`() {
        val item = NotificationItem(id = "n7", kind = "level_up", context = NotificationContext(level = 14))
        assertEquals("You're level 14 now", notificationDetail(item))
        assertNull(notificationDetail(NotificationItem(id = "n8", kind = "level_up")))
    }

    @Test
    fun `a pledge notification names the space it opened or closed`() {
        val context = NotificationContext(space = NotificationSpace(id = "g1", name = "Supporters"))
        val granted = NotificationItem(id = "n9", kind = "pledge_granted", sourceType = "group", context = context)
        val lapsed = granted.copy(kind = "pledge_lapsed")
        assertEquals("Supporters", notificationDetail(granted))
        assertEquals("Supporters — no longer one of your spaces", notificationDetail(lapsed))
    }
}
