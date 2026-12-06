package com.fabledsword.roundtable.users

import com.fabledsword.roundtable.api.MembersApi
import com.fabledsword.roundtable.models.wire.Achievements
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.SharedRoomsPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Looks up other members' public profiles + searches the member directory. */
@Singleton
class MemberRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: MembersApi = retrofit.create()

    suspend fun byHandle(handle: String): Author = api.byHandle(handle)

    suspend fun achievements(userId: String): Achievements = api.achievements(userId)

    /** The channels the caller and [userId] are both in, capped with a true total. */
    suspend fun sharedRooms(userId: String): SharedRoomsPage = api.sharedRooms(userId)

    /** Promotions whose stretch of conversation contains something this member
     *  said — what the community kept of what they said. */
    suspend fun lifted(userId: String): List<Post> = api.lifted(userId).items

    suspend fun search(query: String): List<Author> = api.searchUsers(query).items
}
