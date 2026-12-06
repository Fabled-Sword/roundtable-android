package com.fabledsword.roundtable.groups

import com.fabledsword.roundtable.api.GroupChannelsApi
import com.fabledsword.roundtable.models.wire.ChannelName
import com.fabledsword.roundtable.models.wire.ChannelOrderBody
import com.fabledsword.roundtable.models.wire.GroupChannel
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A space's channels: adding, renaming, removing and arranging them.
 *
 * Its own repository beside [GroupsRepository] and [GroupOffersRepository],
 * which already split browsing a space from negotiating entry to one. This is
 * the third job: changing the space's SHAPE, which only its owner can do.
 *
 * The split was forced by detekt's eleven-function ceiling, but it lands on a
 * line that was already drawn twice.
 */
@Singleton
class GroupChannelsRepository @Inject constructor(
    retrofit: Retrofit,
) {
    private val api: GroupChannelsApi = retrofit.create()

    suspend fun create(groupId: String, name: String): GroupChannel =
        api.create(groupId, ChannelName(name))

    suspend fun rename(roomId: String, name: String): GroupChannel =
        api.rename(roomId, ChannelName(name))

    /** Removing the last one is refused by the server with 409 `last_channel` —
     *  a space with nowhere to talk is a state nothing else knows how to draw. */
    suspend fun delete(roomId: String) = api.delete(roomId)

    /** Rewrite the space's channel order. Takes the whole list; see [moveBy]
     *  for how one tap becomes one. */
    suspend fun reorder(groupId: String, roomIds: List<String>) =
        api.reorder(groupId, ChannelOrderBody(roomIds))
}
