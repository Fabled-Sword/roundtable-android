package com.fabledsword.roundtable.review

import com.fabledsword.roundtable.api.ReviewApi
import com.fabledsword.roundtable.models.wire.Burst
import com.fabledsword.roundtable.models.wire.Highlight
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** The catch-up surface: what happened while you were away.
 *
 *  Fed from two independent places, so they're fetched independently — one
 *  failing shouldn't blank the other, and neither should blank the feed they
 *  sit above. Callers treat an empty result and a failed fetch the same way:
 *  show nothing. A catch-up block that reports its own errors is noise on a
 *  screen whose whole job is to be skimmable.
 */
@Singleton
class ReviewRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: ReviewApi = retrofit.create()

    /** Posts a moderator or a space's owner vouched for. */
    suspend fun highlights(): List<Highlight> = api.highlights().items

    /** Lively stretches of chat nobody has named yet, ranked for this viewer. */
    suspend fun missedBursts(): List<Burst> = api.missedBursts().items
}
