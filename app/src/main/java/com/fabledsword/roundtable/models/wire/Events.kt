package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** RSVP tallies for an event (server rsvp_counts). */
@Serializable
data class RsvpCounts(
    val going: Int = 0,
    val maybe: Int = 0,
    val declined: Int = 0,
)

/**
 * One upcoming event as served by the list endpoint. For a recurring series each
 * expanded instance carries the same [id] but a distinct [occurrenceStart] (and
 * shifted [startsAt]/[endsAt]) so the client can key + link to the specific date.
 * All-day events are pinned to a UTC calendar date; timed events are absolute
 * instants — see util/EventTime for the timezone-correct formatting.
 */
@Serializable
data class EventSummary(
    val id: String,
    val title: String = "",
    val description: String? = null,
    val location: String? = null,
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
    val recurrence: String? = null,
    @SerialName("recurrence_summary") val recurrenceSummary: String? = null,
    @SerialName("occurrence_start") val occurrenceStart: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("rsvp_counts") val rsvpCounts: RsvpCounts = RsvpCounts(),
    @SerialName("my_response") val myResponse: String? = null,
)

/** Attendee lists per RSVP bucket (server attendees). */
@Serializable
data class EventAttendees(
    val going: List<Author> = emptyList(),
    val maybe: List<Author> = emptyList(),
    val declined: List<Author> = emptyList(),
)

/**
 * A single event with its attendees and the viewer's capabilities. Mirrors
 * [EventSummary]'s fields (the wire JSON is flat) plus the detail-only extras.
 */
@Serializable
data class EventDetail(
    val id: String,
    val title: String = "",
    val description: String? = null,
    val location: String? = null,
    @SerialName("starts_at") val startsAt: String = "",
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
    val recurrence: String? = null,
    @SerialName("recurrence_summary") val recurrenceSummary: String? = null,
    @SerialName("occurrence_start") val occurrenceStart: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("rsvp_counts") val rsvpCounts: RsvpCounts = RsvpCounts(),
    @SerialName("my_response") val myResponse: String? = null,
    val attendees: EventAttendees = EventAttendees(),
    @SerialName("can_manage") val canManage: Boolean = false,
    @SerialName("can_participate") val canParticipate: Boolean = false,
)

/** A page of upcoming events (already ordered + occurrence-expanded server-side). */
@Serializable
data class EventPage(
    val items: List<EventSummary> = emptyList(),
)

/**
 * Create/update payload. Times are ISO instants (all-day → a UTC-midnight date).
 * The repeat_* fields describe recurrence (freq daily|weekly|monthly|yearly, plus
 * interval and an until date or an occurrence count); all null = a one-off event.
 */
@Serializable
data class CreateEventInput(
    val title: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String? = null,
    @SerialName("all_day") val allDay: Boolean = false,
    val location: String? = null,
    val description: String? = null,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("repeat_freq") val repeatFreq: String? = null,
    @SerialName("repeat_interval") val repeatInterval: Int? = null,
    @SerialName("repeat_until") val repeatUntil: String? = null,
    @SerialName("repeat_count") val repeatCount: Int? = null,
)

/** Body for setting an RSVP: one of going | maybe | declined. */
@Serializable
data class RsvpRequest(
    val response: String,
)

/** Body for cancelling one occurrence of a recurring series (adds an EXDATE). */
@Serializable
data class SkipRequest(
    @SerialName("occurrence_start") val occurrenceStart: String,
)

/**
 * PATCH body for editing an event. Recurrence is always sent (matching web), so
 * editing rebuilds the rule fresh — dropping any prior skips. [repeatFreq] has no
 * default and is non-null so it's always serialized: "" clears the rule to a
 * one-off, a FREQ value rebuilds it (the server keys on `"repeat_freq" in payload`,
 * so an omitted key would instead preserve the old rule). [allDay] likewise has no
 * default so it's always serialized even when false (the JSON encoder drops nulls
 * and defaults); [location]/[description] send "" to clear.
 */
@Serializable
data class EventUpdate(
    val title: String,
    @SerialName("starts_at") val startsAt: String,
    @SerialName("ends_at") val endsAt: String?,
    @SerialName("all_day") val allDay: Boolean,
    val location: String,
    val description: String,
    @SerialName("repeat_freq") val repeatFreq: String,
    @SerialName("repeat_interval") val repeatInterval: Int? = null,
    @SerialName("repeat_until") val repeatUntil: String? = null,
    @SerialName("repeat_count") val repeatCount: Int? = null,
)
