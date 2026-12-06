package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.api.FeedApi
import com.fabledsword.roundtable.models.wire.FeedPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads a feed page. Retrofit + the base-URL/cookie interceptors handle the live
 *  server target and session. [tag] scopes to one hashtag, [group] to one group's
 *  feed; both null is the main feed. */
@Singleton
class FeedRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: FeedApi = retrofit.create()

    suspend fun page(
        cursor: String? = null,
        tag: String? = null,
        group: String? = null,
        room: String? = null,
    ): FeedPage = api.feed(cursor = cursor, group = group, tag = tag, room = room)
}
