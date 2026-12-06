package com.fabledsword.roundtable.groups

import com.fabledsword.roundtable.api.GroupOffersApi
import com.fabledsword.roundtable.models.wire.GroupAnswer
import com.fabledsword.roundtable.models.wire.GroupInvitation
import com.fabledsword.roundtable.models.wire.GroupInviteRequest
import com.fabledsword.roundtable.models.wire.GroupJoinAsk
import com.fabledsword.roundtable.models.wire.GroupJoinRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Negotiating entry to a space, from both sides.
 *
 *  An invitation and a join request are the same fact — *(space, person) have
 *  not yet agreed* — differing only in who spoke first, so they answer to
 *  different people: an invitation to its invitee, a request to the owner.
 *
 *  Nothing here grants membership on its own. That matters: a membership means
 *  the space's posts reach that person's feed and they're in its channels, so
 *  it only ever follows an explicit yes.
 */
@Singleton
class GroupOffersRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: GroupOffersApi = retrofit.create()

    /** Offer someone a place. Nothing reaches them until they accept. */
    suspend fun invite(groupId: String, userId: String, message: String? = null) =
        api.invite(groupId, GroupInviteRequest(userId = userId, message = message))

    suspend fun invitations(): List<GroupInvitation> = api.invitations().items

    suspend fun answerInvitation(invitationId: String, accept: Boolean) =
        api.answerInvitation(invitationId, GroupAnswer(accept))

    /** Ask to be let into a `request`-policy space. */
    suspend fun requestJoin(groupId: String, message: String? = null) =
        api.requestJoin(groupId, GroupJoinAsk(message))

    suspend fun joinRequests(groupId: String): List<GroupJoinRequest> =
        api.joinRequests(groupId).items

    suspend fun answerJoinRequest(requestId: String, accept: Boolean) =
        api.answerJoinRequest(requestId, GroupAnswer(accept))
}
