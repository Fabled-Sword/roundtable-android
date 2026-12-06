package com.fabledsword.roundtable.announcements

import com.fabledsword.roundtable.api.AnnouncementsApi
import com.fabledsword.roundtable.models.wire.Announcement
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads the service announcements live for this viewer, and puts one away. */
@Singleton
class AnnouncementsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: AnnouncementsApi = retrofit.create()

    suspend fun live(): List<Announcement> = api.live().items

    suspend fun dismiss(id: String) = api.dismiss(id)
}
