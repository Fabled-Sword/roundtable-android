package com.fabledsword.roundtable.store

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {

    /** The transcript, oldest first, with anything not yet delivered last.
     *
     *  **A queued message takes its place when it lands, not when it was typed.**
     *  Queue something at 09:00, reconnect at 11:00, and it belongs after
     *  everything that happened in between — which is where the server's
     *  timestamp will put it. Until then it sits at the bottom, because that is
     *  what "not sent yet" looks like. Ordering by the local time alone would
     *  bury it mid-transcript and then move it, which reads as a glitch. */
    @Query(
        """
        SELECT * FROM messages WHERE roomId = :roomId
        ORDER BY CASE WHEN state = 'sent' THEN 0 ELSE 1 END, createdAt ASC
        """,
    )
    fun observeRoom(roomId: String): Flow<List<MessageEntity>>

    /** A one-shot read of the same thing [observeRoom] watches, for seeding a
     *  screen at open without holding a subscription for its lifetime. */
    @Query(
        """
        SELECT * FROM messages WHERE roomId = :roomId
        ORDER BY CASE WHEN state = 'sent' THEN 0 ELSE 1 END, createdAt ASC
        """,
    )
    suspend fun room(roomId: String): List<MessageEntity>

    @Upsert
    suspend fun upsert(messages: List<MessageEntity>)

    /** Everything still owed to the server, oldest first — the outbox, in send
     *  order. Ordering matters: replies must not overtake what they reply to. */
    @Query("SELECT * FROM messages WHERE state = :state ORDER BY createdAt ASC")
    suspend fun withState(state: String): List<MessageEntity>

    @Query("DELETE FROM messages WHERE key = :key")
    suspend fun delete(key: String)

    /** Keep the newest [keep] in a room, and never evict anything still owed to
     *  the server. A cache that grows forever is its own bug; an outbox that
     *  gets swept away with it is a lost message. */
    @Query(
        """
        DELETE FROM messages WHERE roomId = :roomId AND state = 'sent' AND key NOT IN (
            SELECT key FROM messages WHERE roomId = :roomId AND state = 'sent'
            ORDER BY createdAt DESC LIMIT :keep
        )
        """,
    )
    suspend fun trim(roomId: String, keep: Int)

    @Query("DELETE FROM messages")
    suspend fun clear()
}
