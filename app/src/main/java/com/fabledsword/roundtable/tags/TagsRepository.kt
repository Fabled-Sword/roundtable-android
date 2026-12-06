package com.fabledsword.roundtable.tags

import com.fabledsword.roundtable.api.TagsApi
import com.fabledsword.roundtable.models.wire.TagSuggestion
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What to offer while somebody types a label.
 *
 * Its own repository rather than a method on PromotionsRepository: tags outlive
 * any one promotion — they are one of the stream's two filter axes — and the
 * discovery rail will want the same source when it arrives.
 */
@Singleton
class TagsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: TagsApi = retrofit.create()

    /** Ranked by how used each label already is, so the shared vocabulary is
     *  what gets offered first. An empty query returns the most-used overall. */
    suspend fun suggest(query: String): List<TagSuggestion> = api.autocomplete(query).items
}
