package com.fabledsword.roundtable.promotions

import com.fabledsword.roundtable.api.PromotionsApi
import com.fabledsword.roundtable.models.wire.CreatePromotionRequest
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.PromotionSuggestion
import com.fabledsword.roundtable.models.wire.RetitlePromotionRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Naming a stretch of a room's conversation so it gets a durable home in the
 *  stream. Retrofit + the base-URL/cookie interceptors handle the live target +
 *  session. */
@Singleton
class PromotionsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: PromotionsApi = retrofit.create()

    suspend fun suggest(roomId: String, messageId: String): PromotionSuggestion =
        api.suggest(roomId, messageId)

    suspend fun create(
        roomId: String,
        messageIds: List<String>,
        title: String,
        tags: List<String>,
        isAnnouncement: Boolean,
    ): Post = api.create(
        CreatePromotionRequest(
            title = title,
            roomId = roomId,
            messageIds = messageIds,
            tags = tags,
            isAnnouncement = isAnnouncement,
        ),
    )

    suspend fun retitle(postId: String, title: String, tags: List<String>? = null): Post =
        api.retitle(postId, RetitlePromotionRequest(title = title, tags = tags))
}
