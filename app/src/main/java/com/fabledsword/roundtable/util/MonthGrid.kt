package com.fabledsword.roundtable.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// Month-grid math for the calendar's Month view. Mirrors the web eventTime.ts grid
// helpers (Sunday-start, fixed 6-week grid) so cells + fetch ranges line up.

/** Sunday-first weekday headers for the grid. */
val WEEKDAY_LABELS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

private const val GRID_DAYS = 42 // 6 weeks × 7
private const val WEEK = 7

@Suppress("MagicNumber")
private val END_OF_DAY = LocalTime.of(23, 59, 59)
private val MONTH_LABEL = DateTimeFormatter.ofPattern("MMMM yyyy")
private val FULL_DAY = DateTimeFormatter.ofPattern("EEEE, MMMM d")

/** "June 2026" heading for the visible month. */
fun monthLabel(month: YearMonth): String = month.format(MONTH_LABEL)

/** 42 days (6 weeks × 7, Sunday-start) covering [month] plus its leading/trailing
 *  days, so the grid is always a full rectangle. */
fun monthGridDays(month: YearMonth): List<LocalDate> {
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value % WEEK // days since the preceding Sunday (Sun→0)
    val gridStart = first.minusDays(lead.toLong())
    return (0 until GRID_DAYS).map { gridStart.plusDays(it.toLong()) }
}

/** Day-bucket key ("yyyy-MM-dd") for a calendar date. */
fun dayKeyOf(date: LocalDate): String = date.toString()

/** ISO from/to instants spanning the whole visible grid (device-zone day bounds),
 *  so adjacent-month days shown in the grid still fetch their events. */
fun gridRange(month: YearMonth): Pair<String, String> {
    val days = monthGridDays(month)
    val zone = ZoneId.systemDefault()
    val from = days.first().atStartOfDay(zone).toInstant().toString()
    val to = days.last().atTime(END_OF_DAY).atZone(zone).toInstant().toString()
    return from to to
}

/** "Monday, June 24" heading for the selected day's event list. */
fun fullDayLabel(date: LocalDate): String = date.format(FULL_DAY)

/** The day-bucket key(s) an event occupies: a multi-day all-day event spans every
 *  UTC date from start to end inclusive; everything else lands on a single day. */
fun eventDayKeys(startIso: String, endIso: String?, allDay: Boolean): List<String> {
    val startKey = eventDayKey(startIso, allDay)
    val start = if (allDay && endIso != null) utcDateOf(startIso) else null
    val end = endIso?.let { utcDateOf(it) }
    if (start == null || end == null || end.isBefore(start)) return listOf(startKey)
    return generateSequence(start) { d -> d.plusDays(1).takeIf { !it.isAfter(end) } }
        .map(LocalDate::toString)
        .toList()
}

private fun utcDateOf(iso: String): LocalDate? =
    runCatching { OffsetDateTime.parse(iso).toInstant().atZone(ZoneOffset.UTC).toLocalDate() }.getOrNull()
