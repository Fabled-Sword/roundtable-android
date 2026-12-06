package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.api.PollsApi
import com.fabledsword.roundtable.models.wire.PollPromoteRequest
import com.fabledsword.roundtable.models.wire.PollSummary
import com.fabledsword.roundtable.models.wire.PollVoteRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Acts on polls asked in channels: voting, and, for the person who asked,
 *  closing early and putting the chosen date on the calendar. Each returns the
 *  poll's authoritative updated summary. */
@Singleton
class PollsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: PollsApi = retrofit.create()

    suspend fun vote(pollId: String, optionIds: List<String>): PollSummary =
        api.vote(pollId, PollVoteRequest(optionIds))

    suspend fun close(pollId: String): PollSummary = api.close(pollId)

    suspend fun promote(pollId: String, request: PollPromoteRequest): PollSummary =
        api.promote(pollId, request).poll
}
