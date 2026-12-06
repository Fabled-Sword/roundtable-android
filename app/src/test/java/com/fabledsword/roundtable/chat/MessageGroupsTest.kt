package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ReplyStub
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * The grouping rules, which the web answers identically in
 * frontend/src/utils/messageGroups.ts. If one of these changes, that suite
 * changes with it.
 */
class MessageGroupsTest {

    private val base = Instant.parse("2026-08-20T14:00:00Z")

    private fun msg(
        at: Instant,
        authorId: String? = "ana",
        blocked: Boolean = false,
        replyTo: ReplyStub? = null,
    ) = ChatMessage(
        id = at.toString() + authorId,
        roomId = "r",
        createdAt = at.toString(),
        author = authorId?.let { Author(id = it, displayName = it) },
        blocked = blocked,
        replyTo = replyTo,
    )

    private fun after(gap: Duration, authorId: String? = "ana") = msg(base + gap, authorId)

    /** Midnight is a LOCAL boundary and so is the rule under test, so this
     *  builds the crossing from local wall-clock components — a fixed UTC
     *  instant only straddles midnight in one timezone. */
    private fun localAt(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int = 0) =
        msg(LocalDateTime(year, month, day, hour, minute, second).toInstant(TimeZone.currentSystemDefault()))

    @Test
    fun `the same person speaking twice inside the window is one run`() {
        assertTrue(continuesGroup(msg(base), after(30.seconds)))
    }

    @Test
    fun `the exact boundary is still inside the run`() {
        assertTrue(continuesGroup(msg(base), after(GROUP_WINDOW)))
    }

    @Test
    fun `a moment past the window starts a new run`() {
        assertFalse(continuesGroup(msg(base), after(GROUP_WINDOW + 1.seconds)))
    }

    @Test
    fun `somebody else speaking breaks the run`() {
        assertFalse(continuesGroup(msg(base), after(10.seconds, authorId = "boris")))
    }

    @Test
    fun `the oldest message loaded has nothing to hang under`() {
        assertFalse(continuesGroup(null, msg(base)))
    }

    // A reply brings its own quoted header and reads as a new turn, even when
    // the same person just spoke.
    @Test
    fun `a reply breaks the run`() {
        val reply = msg(base + 10.seconds, replyTo = ReplyStub(id = "x"))
        assertFalse(continuesGroup(msg(base), reply))
    }

    // The placeholder has no name of its own, so it can neither join a run nor
    // lend its name to the next message.
    @Test
    fun `a blocked author breaks the run from either side`() {
        assertFalse(continuesGroup(msg(base, blocked = true), after(10.seconds)))
        assertFalse(continuesGroup(msg(base), msg(base + 10.seconds, blocked = true)))
    }

    // An unknown author must never silently inherit the name above it — that
    // would attribute a system message to whoever last spoke.
    @Test
    fun `an unknown author never joins a run, not even with another unknown`() {
        assertFalse(continuesGroup(msg(base, authorId = null), after(10.seconds, authorId = null)))
    }

    @Test
    fun `a run cannot span a divider, however close the two messages are`() {
        val lastNight = localAt(2026, 8, 20, 23, 59, 30)
        val thisMorning = localAt(2026, 8, 21, 0, 0, 10)
        assertFalse(continuesGroup(lastNight, thisMorning))
    }

    // Clock skew: the honest response is a name and a time, not a silent
    // continuation under a message that claims to be newer.
    @Test
    fun `an out-of-order pair starts a new run`() {
        assertFalse(continuesGroup(after(30.seconds), msg(base)))
    }

    @Test
    fun `an unreadable timestamp gets its own header rather than a guess`() {
        val broken = msg(base).copy(createdAt = "not a date")
        assertFalse(continuesGroup(broken, after(10.seconds)))
        assertFalse(continuesGroup(msg(base), broken))
    }

    @Test
    fun `nothing is drawn above the oldest message loaded`() {
        assertFalse(needsDivider(null, msg(base)))
    }

    @Test
    fun `an ordinary back-and-forth needs no marker`() {
        assertFalse(needsDivider(msg(base), after(5.minutes)))
    }

    // A divider here would draw several rules a day in a quiet room, each
    // labelled with a full date and time, to say "still Wednesday". The pause
    // is legible from the messages' own clock times.
    @Test
    fun `a long silence inside one day earns no marker`() {
        assertFalse(needsDivider(localAt(2026, 8, 20, 9, 0, 0), localAt(2026, 8, 20, 21, 30, 0)))
    }

    @Test
    fun `a short gap across midnight earns one too`() {
        assertTrue(needsDivider(localAt(2026, 8, 20, 23, 59, 30), localAt(2026, 8, 21, 0, 0, 10)))
    }

    // The DATE, with no time on it: one divider per day now, and the time of
    // day lives on every message instead.
    @Test
    fun `today is named, and nothing else`() {
        assertEquals("Today", dividerLabel(base.toString(), now = base))
    }

    @Test
    fun `yesterday is named`() {
        assertEquals("Yesterday", dividerLabel((base - 24.hours).toString(), now = base))
    }

    @Test
    fun `a label carries no clock time, which is the message's job`() {
        val label = dividerLabel(Instant.parse("2026-03-04T14:30:00Z").toString(), now = base)
        assertFalse(label.contains(":"), label)
        assertFalse(label.contains(" at "), label)
    }

    @Test
    fun `the year shows only when it is not this one`() {
        val thisYear = dividerLabel(Instant.parse("2026-03-04T14:00:00Z").toString(), now = base)
        val lastYear = dividerLabel(Instant.parse("2025-03-04T14:00:00Z").toString(), now = base)
        assertFalse(thisYear.contains("2026"), thisYear)
        assertTrue(lastYear.contains("2025"), lastYear)
    }

    @Test
    fun `a junk timestamp labels nothing rather than an error`() {
        assertEquals("", dividerLabel("not a date", now = base))
    }

    @Test
    fun `an hour's silence on the same day is a pause`() {
        assertTrue(isPause(msg(base), after(1.hours)))
    }

    @Test
    fun `a shorter silence is not a pause`() {
        assertFalse(isPause(msg(base), after(59.minutes)))
    }

    @Test
    fun `a change of date is the divider's, not a pause`() {
        val zone = TimeZone.currentSystemDefault()
        val evening = LocalDateTime(2026, 8, 20, 22, 0).toInstant(zone)
        val morning = LocalDateTime(2026, 8, 21, 9, 0).toInstant(zone)
        assertFalse(isPause(msg(evening), msg(morning)))
    }

    @Test
    fun `the first message loaded has no pause before it`() {
        assertFalse(isPause(null, msg(base)))
    }
}
