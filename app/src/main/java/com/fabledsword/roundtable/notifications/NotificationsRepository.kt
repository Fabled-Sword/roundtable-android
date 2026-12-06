package com.fabledsword.roundtable.notifications

import com.fabledsword.roundtable.api.NotificationsApi
import com.fabledsword.roundtable.models.wire.MarkReadRequest
import com.fabledsword.roundtable.models.wire.NotificationPage
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads notifications and marks them read. */
@Singleton
class NotificationsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: NotificationsApi = retrofit.create()

    suspend fun page(cursor: String?): NotificationPage = api.list(cursor)

    suspend fun unreadCount(): Int = api.unreadCount().count

    suspend fun markRead(ids: List<String>?) = api.markRead(MarkReadRequest(ids))
}
