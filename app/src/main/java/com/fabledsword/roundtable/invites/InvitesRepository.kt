package com.fabledsword.roundtable.invites

import com.fabledsword.roundtable.api.InviteApi
import com.fabledsword.roundtable.models.wire.CreateInvite
import com.fabledsword.roundtable.models.wire.Invite
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Creates, lists, and revokes the viewer's invite links. */
@Singleton
class InvitesRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: InviteApi = retrofit.create()

    suspend fun list(): List<Invite> = api.list().items

    suspend fun create(input: CreateInvite): Invite = api.create(input)

    suspend fun revoke(id: String): Invite = api.revoke(id)
}
