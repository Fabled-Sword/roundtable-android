package com.fabledsword.roundtable.events

import com.fabledsword.roundtable.api.EventsApi
import com.fabledsword.roundtable.models.wire.CreateEventInput
import com.fabledsword.roundtable.models.wire.EventDetail
import com.fabledsword.roundtable.models.wire.EventSummary
import com.fabledsword.roundtable.models.wire.EventUpdate
import com.fabledsword.roundtable.models.wire.RsvpRequest
import com.fabledsword.roundtable.models.wire.SkipRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads calendar events and sets the viewer's RSVP. [group] scopes to one
 *  group's events; null is the community calendar. The server expands recurring
 *  series into occurrences within the requested window. */
@Singleton
class EventsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: EventsApi = retrofit.create()

    suspend fun list(
        group: String? = null,
        from: String? = null,
        to: String? = null,
    ): List<EventSummary> = api.list(group = group, from = from, to = to).items

    suspend fun get(id: String): EventDetail = api.get(id)

    suspend fun create(input: CreateEventInput): EventSummary = api.create(input)

    suspend fun update(id: String, input: EventUpdate): EventSummary = api.update(id, input)

    suspend fun rsvp(id: String, response: String) = api.rsvp(id, RsvpRequest(response))

    suspend fun clearRsvp(id: String) = api.clearRsvp(id)

    suspend fun delete(id: String) = api.delete(id)

    suspend fun skip(id: String, occurrenceStart: String) = api.skip(id, SkipRequest(occurrenceStart))
}
