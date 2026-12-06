package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * When a message continues the one above it, and when the transcript owes the
 * reader a time marker.
 *
 * The twin of the web's `utils/messageGroups.ts`, deliberately kept in step: a
 * run that groups on one client and not on the other is the same conversation
 * with two different shapes. Change one, change both.
 *
 * The two questions are related, not independent — a divider is a visible break
 * in time, so a group can never span one. [continuesGroup] asks [needsDivider]
 * rather than re-deriving that from its own arithmetic.
 */

/**
 * How long a run of messages stays one run.
 *
 * Seven minutes, matching Discord, which is what most members are used to. It
 * started at two, and two turned out to restate the name far more often than a
 * reader wants: somebody thinking between messages got a fresh header for each
 * thought.
 *
 * The cost of a longer window is that a name can sit several messages up the
 * screen from the one you are reading. That is bounded by the divider rule
 * below — a run can never cross a date line — and by replies, which always
 * start a new run because they carry their own header.
 */
val GROUP_WINDOW = 7.minutes

/**
 * Whether a marker belongs between these two — which now means: does the DATE
 * change here.
 *
 * Not on hour-long gaps: in a quiet room that would draw a rule across the
 * transcript several times a day, each labelled with a full date and time —
 * "August 12 at 4:42 PM" above "August 12 at 10:55 PM" — which is a lot of
 * furniture to say "still Wednesday". So: a date line per day, and a time on
 * every message.
 *
 * An hour's pause is still marked. A pause of an hour or more is shown as space
 * before the message ([isPause]), and the time beside each name says how long
 * it was.
 *
 * [previous] is the OLDER message. Nothing before the oldest one loaded: the top
 * of the window is not a gap in the conversation, it is the edge of what has
 * been fetched.
 */
fun needsDivider(previous: ChatMessage?, current: ChatMessage): Boolean {
    val before = previous?.let { instantOf(it.createdAt) }
    val now = instantOf(current.createdAt)
    if (before == null || now == null) return false
    // A date that changes without saying so is the one case where a reader
    // silently misdates a message. Nothing else earns a rule across the page.
    return dayOf(before) != dayOf(now)
}

/**
 * How long a silence has to be before the transcript shows it. Past an hour the
 * next message starts a new stretch of conversation rather than answering the
 * last one, and a reader skimming should see that without reading clock times.
 */
val PAUSE = 1.hours

/**
 * Whether a long pause comes before [current] on the same day.
 *
 * Shown as space, not a rule. A rule with a label for every hour-long gap was
 * tried and removed as too much furniture in a quiet room;
 * white space says "time passed here" without adding anything to
 * read, and the message's own time says how much. A change of date is the
 * divider's job, so it is not a pause as well.
 */
fun isPause(previous: ChatMessage?, current: ChatMessage): Boolean {
    val gap = previous?.takeUnless { needsDivider(it, current) }?.let { gapBetween(it, current) }
    return gap != null && gap >= PAUSE
}

/**
 * Whether [current] hangs under [previous]'s name instead of restating it.
 *
 * Every `false` here is a header being drawn, so each one is a case where the
 * name genuinely carries information: a different author, or an unknown one
 * (which must never silently inherit the name above it); a REPLY, which brings
 * its own quoted header and reads as a new turn even when the same person just
 * spoke; either side of a blocked author's placeholder, which has no name of its
 * own; and anything a divider separates.
 *
 * That last one is load-bearing and stays so even though a divider now means
 * only a day: a run reaching across the rule leaves its first message sitting
 * under a date line with nobody's name on it. The two-minute window does the
 * rest: a message after an hour's silence always starts a new group.
 *
 * Out-of-order timestamps start a new group rather than being folded in. A
 * negative gap means something is wrong with the clock, and the honest response
 * to that is a name and a time, not a silent continuation.
 */
fun continuesGroup(previous: ChatMessage?, current: ChatMessage): Boolean {
    val gap = previous?.let { gapBetween(it, current) }
    if (previous == null || gap == null) return false
    val author = current.author?.id
    val sameVoice = author != null && previous.author?.id == author
    val nothingBetween = !previous.blocked && !current.blocked && current.replyTo == null
    return sameVoice && nothingBetween && !needsDivider(previous, current) &&
        !gap.isNegative() && gap <= GROUP_WINDOW
}

/**
 * What a divider says: the DATE. No time.
 *
 * It fires once per day, so the date is the whole content; the time belongs to
 * the messages, every one of which shows its own.
 *
 * [now] is injectable so the relative half is testable without freezing the
 * clock.
 */
fun dividerLabel(iso: String, now: Instant = Clock.System.now()): String {
    val at = instantOf(iso) ?: return ""
    val zone = TimeZone.currentSystemDefault()
    val today = now.toLocalDateTime(zone).date
    val day = at.toLocalDateTime(zone).date
    val date = when (day) {
        today -> "Today"
        // By the calendar, not by subtracting 24 hours — the two disagree on
        // the days a clock changes.
        today.minus(DatePeriod(days = 1)) -> "Yesterday"
        // A pattern rather than a localized style: every localized style either
        // drops the day or forces the year, and the year is exactly what should
        // disappear inside the current one. Month NAMES still follow the
        // device's locale.
        else -> java.time.LocalDate.of(day.year, day.monthNumber, day.dayOfMonth)
            .format(if (day.year == today.year) SAME_YEAR else OTHER_YEAR)
    }
    return date
}

/** Unparseable is null rather than an exception or an epoch: a message with a
 *  broken timestamp gets its own header and no divider, which is the safe way
 *  to be wrong. */
private fun instantOf(iso: String): Instant? = runCatching { Instant.parse(iso) }.getOrNull()

private fun dayOf(at: Instant): LocalDate = at.toLocalDateTime(TimeZone.currentSystemDefault()).date

private fun gapBetween(previous: ChatMessage, current: ChatMessage): Duration? {
    val before = instantOf(previous.createdAt)
    val now = instantOf(current.createdAt)
    return if (before == null || now == null) null else now - before
}

private val SAME_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d")
private val OTHER_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM d, yyyy")
