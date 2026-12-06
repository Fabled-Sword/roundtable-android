package com.fabledsword.roundtable.util

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Calendar date/time formatting. All-day events denote a timezone-free calendar
// date (stored at UTC midnight) → read in UTC so they never drift across the day
// line; timed events are absolute instants → shown in the device's zone.

private val DAY_SHORT = DateTimeFormatter.ofPattern("EEE, MMM d")
private val DAY_SHORT_YEAR = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
private val DAY_FULL = DateTimeFormatter.ofPattern("EEEE, MMMM d")
private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

private fun parseInstant(iso: String): Instant? =
    runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()

private fun zoned(iso: String, allDay: Boolean): ZonedDateTime? {
    val instant = parseInstant(iso) ?: return null
    return instant.atZone(if (allDay) ZoneOffset.UTC else ZoneId.systemDefault())
}

/** Day-bucket key ("yyyy-MM-dd") for grouping the agenda by day. */
fun eventDayKey(iso: String, allDay: Boolean): String =
    zoned(iso, allDay)?.toLocalDate()?.toString() ?: ""

/** Short day heading, e.g. "Mon, Jun 24" — with the year when it isn't this
 *  one ("Sun, Jul 4, 2027"). A yearly event's next date can be most of a year
 *  out, and without the year it read as one that had already passed. */
fun eventDayLabel(iso: String, allDay: Boolean, today: LocalDate = LocalDate.now()): String {
    val day = zoned(iso, allDay) ?: return ""
    return day.format(if (day.year == today.year) DAY_SHORT else DAY_SHORT_YEAR)
}

/** Local clock time, e.g. "3:30 PM" — timed events only. */
fun eventTimeLabel(iso: String): String =
    zoned(iso, false)?.format(TIME) ?: ""

/** Full "when" line for the detail screen: a day heading plus the time range, or
 *  an all-day span (with the inclusive end date when it runs multiple days). */
fun eventWhenLabel(startIso: String, endIso: String?, allDay: Boolean): String {
    val start = zoned(startIso, allDay) ?: return ""
    return if (allDay) allDayLabel(start, endIso) else timedLabel(start, endIso)
}

private fun allDayLabel(start: ZonedDateTime, endIso: String?): String {
    val end = endIso?.let { zoned(it, true) }
    val endLabel = if (end != null && end.toLocalDate() != start.toLocalDate()) {
        " – ${end.format(DAY_FULL)}"
    } else {
        ""
    }
    return "${start.format(DAY_FULL)}$endLabel · All day"
}

private fun timedLabel(start: ZonedDateTime, endIso: String?): String {
    val endTime = endIso?.let { eventTimeLabel(it) }?.takeIf { it.isNotEmpty() }
    val range = if (endTime != null) "${start.format(TIME)} – $endTime" else start.format(TIME)
    return "${start.format(DAY_FULL)} · $range"
}

/** End instant for one occurrence of a recurring series: the series' duration
 *  ([startIso]→[endIso]) applied to the occurrence start [occIso]. Null when the
 *  series has no end, or any bound is unparseable. */
fun shiftedEnd(startIso: String, endIso: String?, occIso: String): String? {
    val start = parseInstant(startIso)
    val end = endIso?.let { parseInstant(it) }
    val occ = parseInstant(occIso)
    return if (start != null && end != null && occ != null) {
        occ.plusMillis(end.toEpochMilli() - start.toEpochMilli()).toString()
    } else {
        null
    }
}
