package com.fabledsword.roundtable.store

import com.fabledsword.roundtable.models.wire.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** A message as the transcript wants it: the wire shape, plus whether this
 *  device is still waiting to hand it over. */
data class StoredMessage(
    val message: ChatMessage,
    val state: String,
    /** Our copy of a queued attachment, so a restart can still show what is
     *  being sent rather than a caption with nothing above it. */
    val localImage: String? = null,
    /** Set when that attachment is a FILE, and holding what it is called — the
     *  only thing a queued file has to show for itself. */
    val localFileName: String? = null,
) {
    val pending: Boolean get() = state == MessageEntity.PENDING
    val failed: Boolean get() = state == MessageEntity.FAILED
}

/**
 * Reading and writing the on-device transcript.
 *
 * Sits between the DAO and everything else so the JSON round-trip lives in one
 * place, and so callers deal in `ChatMessage` — the same type the API returns —
 * rather than in rows.
 */
@Singleton
class MessageStore @Inject constructor(
    private val db: RoundtableDatabase,
    private val json: Json,
) {
    private val dao = db.messages()

    /** The stored transcript for a room, newest last, updating as it changes. */
    fun observe(roomId: String): Flow<List<StoredMessage>> =
        dao.observeRoom(roomId).map { rows -> rows.mapNotNull(::decode) }

    /** What is on disk for a room right now, newest first — the order the
     *  transcript renders in. Empty is a normal answer: a room never opened on
     *  this device has nothing stored, which is not an error. */
    suspend fun cached(roomId: String): List<StoredMessage> =
        dao.room(roomId).mapNotNull(::decode).reversed()

    /** Take what the server says. Sent messages replace whatever was held under
     *  the same key, and a message this device sent replaces its own pending row
     *  — matched on the client id, which is the entire reason the server echoes
     *  one. */
    suspend fun putServerMessages(roomId: String, messages: List<ChatMessage>) {
        // A message this device sent comes back keyed by its server id, so the
        // pending row it replaces — keyed by the client id — has to go, or the
        // transcript shows the same message twice. This is the whole reason the
        // server echoes the key.
        messages.mapNotNull { it.clientId }.forEach { dao.delete(it) }
        dao.upsert(messages.map { encode(roomId, it, MessageEntity.SENT, null, null) })
        dao.trim(roomId, KEEP_PER_ROOM)
    }

    /** Hold a message this device has not managed to send yet. Written before
     *  the request, so it survives the app being killed mid-send. */
    suspend fun putPending(
        roomId: String,
        message: ChatMessage,
        bodyText: String,
        replyToId: String?,
        localImage: String? = null,
        localFileName: String? = null,
        mentionsJson: String? = null,
    ) {
        dao.upsert(
            listOf(
                encode(roomId, message, MessageEntity.PENDING, bodyText, replyToId, localImage)
                    .copy(localFileName = localFileName, mentionsJson = mentionsJson),
            ),
        )
    }

    /** Remember that the upload half succeeded, so a retry resumes at the send
     *  rather than uploading the same attachment again. */
    suspend fun markUploaded(entity: MessageEntity, mediaId: String) {
        dao.upsert(listOf(entity.copy(mediaId = mediaId)))
    }

    suspend fun markFailed(entity: MessageEntity) {
        dao.upsert(listOf(entity.copy(state = MessageEntity.FAILED)))
    }

    suspend fun pending(): List<MessageEntity> = dao.withState(MessageEntity.PENDING)

    suspend fun drop(key: String) = dao.delete(key)

    /** Signing out. The store holds another member's conversations otherwise. */
    suspend fun clear() = dao.clear()

    private fun encode(
        roomId: String,
        message: ChatMessage,
        state: String,
        bodyText: String?,
        replyToId: String?,
        localImage: String? = null,
    ) = MessageEntity(
        // Keyed by server id once it has one; before that, by the id this device
        // minted. The row moves to its server key when the send lands.
        key = if (state == MessageEntity.SENT) message.id else (message.clientId ?: message.id),
        roomId = roomId,
        clientId = message.clientId,
        createdAt = message.createdAt,
        state = state,
        json = json.encodeToString(ChatMessage.serializer(), message),
        bodyText = bodyText,
        replyToId = replyToId,
        localImage = localImage,
    )

    /** A row that will not decode is dropped rather than thrown.
     *
     *  It means the wire model changed under a cache written by an older build,
     *  which is a normal consequence of shipping — and the server has the real
     *  copy. Refusing to render the whole room over one stale row would turn a
     *  cosmetic problem into an outage. */
    private fun decode(row: MessageEntity): StoredMessage? =
        runCatching { json.decodeFromString(ChatMessage.serializer(), row.json) }
            .getOrNull()
            ?.let { StoredMessage(it, row.state, row.localImage, row.localFileName) }

    private companion object {
        /** Enough to open a room and scroll a little without touching the
         *  network; not so much that a year of a busy channel lives on a phone. */
        const val KEEP_PER_ROOM = 200
    }
}
