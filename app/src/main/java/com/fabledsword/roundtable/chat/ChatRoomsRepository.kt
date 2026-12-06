package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.api.ChatRoomsApi
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.models.wire.CreateRoomRequest
import com.fabledsword.roundtable.models.wire.NotifyLevelRequest
import com.fabledsword.roundtable.models.wire.ReorderPinsRequest
import com.fabledsword.roundtable.models.wire.RoomPinRequest
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Room-level management (mute/pin/leave, and — as P4.4 lands — create/reorder/
 *  search), split from [ChatRepository] so each stays cohesive. */
@Singleton
class ChatRoomsRepository @Inject constructor(retrofit: Retrofit) {
    private val api: ChatRoomsApi = retrofit.create()

    /** Open (or find) the DM with [userId]; returns the room. */
    suspend fun createDm(userId: String): ChatRoom =
        api.createRoom(CreateRoomRequest(kind = "dm", userId = userId))

    /** Create a standing room named [name] with [memberIds] (creator joins as admin);
     *  returns the room. */
    suspend fun createStanding(name: String, memberIds: List<String>): ChatRoom =
        api.createRoom(CreateRoomRequest(kind = "standing", name = name, memberIds = memberIds))

    /** Mute or unmute [roomId] for the viewer (silences its unread badge). */
    suspend fun setNotifyLevel(roomId: String, level: String) =
        api.setNotifyLevel(roomId, NotifyLevelRequest(level = level))

    /** Pin or unpin [roomId] to the top of the viewer's room list. */
    suspend fun setPin(roomId: String, pinned: Boolean) = api.setPin(roomId, RoomPinRequest(pinned = pinned))

    /** Leave [roomId] (rejected by the server for mandatory auto-join rooms). */
    suspend fun leave(roomId: String) = api.leave(roomId)

    /** Clear every unread at once; returns how many conversations went quiet.
     *  Here rather than beside [ChatRepository.markRead] because it acts on the
     *  LIST, the way mute, pin and leave do — one room's read marker is that
     *  room's business, the whole list's is this class's. */
    suspend fun markAllRead(): Int = api.markAllRead().rooms

    /** Set the order of the viewer's pinned rooms ([orderedIds] top-to-bottom). */
    suspend fun reorderPins(orderedIds: List<String>) = api.reorderPins(ReorderPinsRequest(orderedIds = orderedIds))
}
