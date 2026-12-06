package com.fabledsword.roundtable.badges

import com.fabledsword.roundtable.api.BadgesApi
import com.fabledsword.roundtable.api.RolesApi
import com.fabledsword.roundtable.models.wire.DisplayBadges
import com.fabledsword.roundtable.models.wire.PinsRequest
import com.fabledsword.roundtable.models.wire.RolesBadges
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads the role + display-badge registries used to render badges beside a
 *  member's name (the web loads these app-wide; the app fetches per profile). */
@Singleton
class BadgesRepository @Inject constructor(retrofit: Retrofit) {
    private val rolesApi: RolesApi = retrofit.create()
    private val badgesApi: BadgesApi = retrofit.create()

    suspend fun rolesBadges(): RolesBadges = rolesApi.badges()

    suspend fun displayBadges(): DisplayBadges = badgesApi.display()

    /** Pin the caller's display badges (≤3); returns the stored, validated set. */
    suspend fun pins(badgeIds: List<String>): List<String> = badgesApi.pins(PinsRequest(badgeIds)).pinned
}
