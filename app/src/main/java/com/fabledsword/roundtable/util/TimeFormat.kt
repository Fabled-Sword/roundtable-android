package com.fabledsword.roundtable.util

import kotlinx.datetime.Instant
import kotlinx.datetime.toJavaInstant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * How a moment is written on screen.
 *
 * Split out of FeedFormat, which had grown into media URLs, spoilers, HTML
 * flattening and this — and tipped over detekt's per-file ceiling when
 * `absoluteTime` arrived. The ceiling was right about the shape: telling
 * somebody WHEN is its own job, and it is the one every screen does.
 */

private const val MINUTE = 60L
private const val HOUR = 3600L
private const val DAY = 86_400L
private const val WEEK = 604_800L

/**
 * Compact relative age, e.g. "now", "5m", "3h", "2d", "4w".
 *
 * [now] is a PARAMETER rather than a `Clock.System.now()` read inside, and that
 * is the whole point. This is called from composables, and the wall clock is
 * not observable state — so Compose had no reason to ever re-run it, and the
 * string it produced was computed once and then frozen. A channel row said "5m"
 * for three hours and only corrected itself when navigating away and back built
 * a fresh composition.
 *
 * Taking the instant makes the dependency visible: callers pass [rememberNow],
 * which ticks, and Compose recomposes when it does. It also makes this testable
 * without a clock to stub.
 *
 * PAST instants only — see [absoluteTime] for anything that has not happened
 * yet. A future instant here is clock skew between the server and the phone, so
 * it clamps to "now" rather than rendering a negative age; that is a second of
 * disagreement, not a fact about the future.
 */
fun relativeTime(iso: String, now: Instant): String {
    val then = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    val seconds = (now - then).inWholeSeconds
    return when {
        seconds < MINUTE -> "now"
        seconds < HOUR -> "${seconds / MINUTE}m"
        seconds < DAY -> "${seconds / HOUR}h"
        seconds < WEEK -> "${seconds / DAY}d"
        else -> "${seconds / WEEK}w"
    }
}

private val ABSOLUTE = DateTimeFormatter.ofPattern("d MMM, h:mm a")

/**
 * A definite local date and time, e.g. "25 Aug, 6:00 PM".
 *
 * For instants in the FUTURE, where a relative age is not merely imprecise but
 * wrong: `relativeTime` measures how long ago something happened, so every
 * future instant fell into its `seconds < MINUTE` arm and a suspension ending
 * next Tuesday rendered "until now".
 *
 * Absolute rather than "in 6h" because these are deadlines somebody plans
 * around. "Until 6pm Tuesday" survives being read twice; "in 6h" is wrong the
 * moment they look away, and needs a ticking clock to stay true — which for a
 * date days out is machinery for nothing.
 */
fun absoluteTime(iso: String): String {
    val then = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    return ABSOLUTE.format(then.toJavaInstant().atZone(ZoneId.systemDefault()))
}

/**
 * The time of day a message was said, in the reader's own zone.
 *
 * Not a RELATIVE stamp ("1w", "6d"), which would repeat the coarser half of
 * what the date divider above it already says. The date belongs to the
 * divider; this is the part it does not carry.
 *
 * Localised, so a device set to 24-hour time gets 21:25 rather than 9:25 PM.
 */
fun clockTime(iso: String): String {
    val then = runCatching { Instant.parse(iso) }.getOrNull() ?: return ""
    return CLOCK.format(then.toJavaInstant().atZone(ZoneId.systemDefault()))
}

private val CLOCK: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
