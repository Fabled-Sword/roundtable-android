package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Turn a closed scheduling poll's chosen date into a calendar event. The
 *  asker picks the option (the most-voted one by default) and names the event.
 *  [durationMinutes] is 0 for an all-day date. Server: polls/routes.promote. */
@Serializable
data class PollPromoteRequest(
    val title: String,
    @SerialName("option_id") val optionId: String,
    @SerialName("duration_minutes") val durationMinutes: Int,
    val location: String? = null,
)

/** The promote answer: the poll, now carrying the new event's id. */
@Serializable
data class PollPromoted(val poll: PollSummary)
