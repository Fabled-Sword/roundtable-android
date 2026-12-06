package com.fabledsword.roundtable.invites

import com.fabledsword.roundtable.api.InviteApi
import com.fabledsword.roundtable.models.wire.InviteInfo
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Validates invite tokens (unauthenticated) for the Join flow. */
@Singleton
class InviteRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: InviteApi = retrofit.create()

    suspend fun validate(token: String): InviteInfo = api.validate(token)
}
