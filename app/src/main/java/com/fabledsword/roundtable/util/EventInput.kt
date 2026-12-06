package com.fabledsword.roundtable.util

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Bridges the compose form's split date/time inputs to the stored ISO instants,
// and formats the picked values back for display. Mirrors the web's eventTime.ts.

/** Default start hour for a fresh timed event. */
const val DEFAULT_HOUR = 9

/** Default length (minutes) of a timed event. */
const val DEFAULT_DURATION_MIN = 60

/** Length presets for a timed event (minutes → label); end = start + minutes. */
@Suppress("MagicNumber")
val DURATION_PRESETS: List<Pair<Int, String>> = listOf(
    15 to "15 min",
    30 to "30 min",
    45 to "45 min",
    60 to "1 hour",
    90 to "1.5 hours",
    120 to "2 hours",
    180 to "3 hours",
    240 to "4 hours",
)

private val INPUT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy")
private val INPUT_TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** ISO instant for a timed event: the wall-clock read in the device's zone. */
fun timedStartIso(date: LocalDate, time: LocalTime): String =
    date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toString()

/** ISO instant for an all-day date: UTC midnight, so the day can't drift zones. */
fun allDayIso(date: LocalDate): String =
    date.atStartOfDay(ZoneOffset.UTC).toInstant().toString()

/** [iso] shifted forward by [minutes] — a timed event's end from its duration. */
fun plusMinutesIso(iso: String, minutes: Int): String =
    OffsetDateTime.parse(iso).toInstant().plus(Duration.ofMinutes(minutes.toLong())).toString()

/** The LocalDate a Material date picker's UTC-midnight millis represents. */
fun pickedDate(utcMillis: Long): LocalDate =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

fun formatInputDate(date: LocalDate): String = date.format(INPUT_DATE)

fun formatInputTime(time: LocalTime): String = time.format(INPUT_TIME)

// ── Edit prefill: a stored event's ISO back to the form's split date/time ─────

/** The LocalDate a stored start represents — UTC parts for all-day (a tz-free
 *  calendar date), device-zone parts for a timed instant. */
fun isoToLocalDate(iso: String, allDay: Boolean): LocalDate =
    runCatching {
        val zone = if (allDay) ZoneOffset.UTC else ZoneId.systemDefault()
        OffsetDateTime.parse(iso).toInstant().atZone(zone).toLocalDate()
    }.getOrDefault(LocalDate.now())

/** The device-local clock time of a stored timed start. */
fun isoToLocalTime(iso: String): LocalTime =
    runCatching {
        OffsetDateTime.parse(iso).toInstant().atZone(ZoneId.systemDefault()).toLocalTime()
    }.getOrDefault(LocalTime.of(DEFAULT_HOUR, 0))

/** Minutes between a stored start and end, for recovering the duration preset
 *  (falls back to the default when there's no end or the values don't parse). */
fun durationMinutesOf(startIso: String, endIso: String?): Int {
    endIso ?: return DEFAULT_DURATION_MIN
    return runCatching {
        val start = OffsetDateTime.parse(startIso).toInstant()
        val end = OffsetDateTime.parse(endIso).toInstant()
        Duration.between(start, end).toMinutes().toInt().coerceAtLeast(1)
    }.getOrDefault(DEFAULT_DURATION_MIN)
}
