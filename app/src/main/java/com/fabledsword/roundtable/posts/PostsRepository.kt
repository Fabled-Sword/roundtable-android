package com.fabledsword.roundtable.posts

import com.fabledsword.roundtable.api.PostsApi
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.RepliesPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reading a post, and taking your own back down.
 *
 *  There is no create or edit here: a post is a promoted chat message, made
 *  through the promotions endpoint rather than written. Retrofit + the
 *  base-URL/cookie interceptors handle the live target + session.
 */
@Singleton
class PostsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: PostsApi = retrofit.create()

    suspend fun get(id: String): Post = api.get(id)

    /** A post's replies, oldest first, a page at a time from [cursor]. */
    suspend fun replies(id: String, cursor: String? = null): RepliesPage = api.replies(id, cursor)

    suspend fun delete(id: String) = api.delete(id)

    /** Undelete. The server allows a moderator anything, and an author only
     *  what they removed themselves — a moderator's takedown stays down. */
    suspend fun restore(id: String) = api.restore(id)
}
