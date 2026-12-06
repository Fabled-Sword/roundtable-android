package com.fabledsword.roundtable.content

import com.fabledsword.roundtable.api.ContentApi
import com.fabledsword.roundtable.models.wire.ContentVersion
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Edit history for a post or a chat message.
 *
 * One repository for both, because it is one endpoint — the target type is a
 * path segment, not a different resource. Readable by any member while the
 * content is live; once removed, only its author and moderators may open it,
 * which the server enforces rather than the client.
 */
@Singleton
class HistoryRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: ContentApi = retrofit.create()

    suspend fun versions(targetType: String, targetId: String): List<ContentVersion> =
        api.history(targetType, targetId).items

    companion object {
        const val POST = "post"
        const val MESSAGE = "message"
    }
}
