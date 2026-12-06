package com.fabledsword.roundtable.util

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Client mirror of the backend recurrence subset (events/recurrence.py): the
// compose-form model plus conversions to the API's repeat_* fields and back from
// the stored RRULE string. Matches the web utils/recurrence.ts.

/** Recurrence frequency; [name] is the wire value (DAILY|WEEKLY|MONTHLY|YEARLY). */
enum class RepeatFreq { DAILY, WEEKLY, MONTHLY, YEARLY }

/** How a repeating series ends. */
enum class RepeatEnd { NEVER, UNTIL, COUNT }

/** The compose-form recurrence model. [freq] null = does not repeat. */
data class RepeatSpec(
    val freq: RepeatFreq? = null,
    val interval: Int = 1,
    val end: RepeatEnd = RepeatEnd.NEVER,
    val until: LocalDate? = null,
    val count: Int = DEFAULT_REPEAT_COUNT,
)

/** Default occurrence count for an "After N times" rule. */
const val DEFAULT_REPEAT_COUNT = 10

private const val MAX_INTERVAL = 99
private const val MAX_COUNT = 365
private const val DATE_STAMP_CHARS = 8 // yyyyMMdd prefix of an iCal UTC stamp

@Suppress("MagicNumber")
private val END_OF_DAY = LocalTime.of(23, 59, 59)
private val RRULE_RE = Regex("RRULE:([^\r\n]+)", RegexOption.IGNORE_CASE)
private val BASIC_DATE: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE
private val UNIT_LABELS = mapOf(
    RepeatFreq.DAILY to "day(s)",
    RepeatFreq.WEEKLY to "week(s)",
    RepeatFreq.MONTHLY to "month(s)",
    RepeatFreq.YEARLY to "year(s)",
)

/** "day(s)" / "week(s)" / … unit label for the "Every N …" row. */
fun repeatUnitLabel(freq: RepeatFreq?): String = freq?.let { UNIT_LABELS[it] } ?: ""

/** repeat_freq wire value: the FREQ name, or "" to clear the rule on edit. */
fun repeatFreqWire(spec: RepeatSpec): String = spec.freq?.name ?: ""

/** repeat_interval to send, or null when the event doesn't repeat. */
fun repeatIntervalValue(spec: RepeatSpec): Int? =
    if (spec.freq == null) null else spec.interval.coerceIn(1, MAX_INTERVAL)

/** repeat_count to send (only for an "After N times" rule), else null. */
fun repeatCountValue(spec: RepeatSpec): Int? =
    if (spec.freq != null && spec.end == RepeatEnd.COUNT) spec.count.coerceIn(1, MAX_COUNT) else null

/** repeat_until ISO instant — inclusive through the end of the chosen local day,
 *  matching the web (`${until}T23:59:59` → toISOString). Null unless an "until" rule. */
fun repeatUntilIso(spec: RepeatSpec): String? {
    val date = spec.until
    if (spec.freq == null || spec.end != RepeatEnd.UNTIL || date == null) return null
    return date.atTime(END_OF_DAY).atZone(ZoneId.systemDefault()).toInstant().toString()
}

/** Stored RRULE string → RepeatSpec, for prefilling the edit form. */
fun parseRepeat(text: String?): RepeatSpec {
    val fields = rruleFields(text) ?: return RepeatSpec()
    val freq = runCatching { RepeatFreq.valueOf(fields["FREQ"].orEmpty().uppercase()) }.getOrNull()
    return if (freq == null) {
        RepeatSpec()
    } else {
        RepeatSpec(
            freq = freq,
            interval = fields["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            end = endOf(fields),
            until = fields["UNTIL"]?.let(::parseUntilDate),
            count = fields["COUNT"]?.toIntOrNull() ?: DEFAULT_REPEAT_COUNT,
        )
    }
}

private fun rruleFields(text: String?): Map<String, String>? {
    val body = text?.let { RRULE_RE.find(it) }?.groupValues?.get(1) ?: return null
    return body.split(";").mapNotNull { part ->
        val kv = part.split("=", limit = 2)
        val key = kv[0].trim().uppercase()
        if (key.isEmpty()) null else key to kv.getOrElse(1) { "" }.trim()
    }.toMap()
}

private fun endOf(fields: Map<String, String>): RepeatEnd = when {
    fields.containsKey("UNTIL") -> RepeatEnd.UNTIL
    fields.containsKey("COUNT") -> RepeatEnd.COUNT
    else -> RepeatEnd.NEVER
}

private fun parseUntilDate(stamp: String): LocalDate? =
    runCatching { LocalDate.parse(stamp.take(DATE_STAMP_CHARS), BASIC_DATE) }.getOrNull()
