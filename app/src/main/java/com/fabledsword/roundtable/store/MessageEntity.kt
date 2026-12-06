package com.fabledsword.roundtable.store

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One message on disk — sent, or waiting to be.
 *
 * **The cache and the outbox are one table**, because an unsent message is a
 * cached message with a state. Two tables would mean two
 * queries a screen has to merge, and a transcript assembled from two sources
 * gets its ordering wrong the first time someone sends while scrolled up.
 *
 * [key] is the server id once there is one, and the client id before that. The
 * row is rewritten under its server key when the send lands, which is why
 * [clientId] survives on sent rows: it is what a socket frame is matched
 * against to recognise a message this device already has.
 *
 * The wire model is stored as [json] rather than shredded into columns. A cache
 * has no business owning a second definition of what a message is — every field
 * would have to be kept in step with `ChatMessage` by hand, and the first one
 * that drifts is a field the app silently stops showing after a restart.
 */
@Entity(
    tableName = "messages",
    indices = [
        // The transcript query.
        Index(value = ["roomId", "createdAt"]),
        // Reconciling an arriving message against one this device sent.
        Index(value = ["clientId"]),
        // The outbox sweep: everything not yet sent, oldest first.
        Index(value = ["state", "createdAt"]),
    ],
)
data class MessageEntity(
    @PrimaryKey val key: String,
    val roomId: String,
    val clientId: String?,
    /** ISO 8601, and sortable as a string because Postgres emits it UTC. */
    val createdAt: String,
    val state: String,
    /** The serialized `ChatMessage`. For a pending row this is one the client
     *  built itself, so the transcript can render it before it exists anywhere
     *  else. */
    val json: String,
    /** The raw text a pending send needs to retry with. Null once sent — the
     *  server's rendered body is authoritative from then on. */
    val bodyText: String?,
    val replyToId: String?,
    /** Our own copy of a picked attachment — a picture or a file — or null for a
     *  plain text message. Never the picker's URI: that grant dies with the
     *  process, and a queued attachment has to outlive one. See [PendingUploads].
     *
     *  The column is still called `localImage` because it predates files and
     *  minSdk 26 has no `ALTER TABLE … RENAME COLUMN`; rebuilding the one table
     *  that holds unsendable messages to improve a name is a poor trade. */
    val localImage: String? = null,
    /** The asset id once the upload has succeeded.
     *
     *  Persisted between the two halves of an attachment send because
     *  **uploading is not idempotent**. Upload succeeds, send fails, retry —
     *  without this the retry uploads again and leaves an orphan asset on the
     *  server every time. With it, a retry resumes at the step that failed. */
    val mediaId: String? = null,
    /** What a queued FILE is called, and the flag that says it is one.
     *
     *  Null means [localImage] holds a picture. Non-null means it holds a file,
     *  and this is the name to upload it under — the server reads the extension
     *  off that name to decide whether this instance carries the kind of file at
     *  all, so an upload without it is refused for having no extension. */
    val localFileName: String? = null,
    /** The people and roles this message mentions, as the serialized picker
     *  items that produced them.
     *
     *  Carried on the ROW because the doc is built at send time, which can be
     *  minutes or a reboot after the message was composed — the same reason the
     *  attachment's name is here. Null for a message that mentions nobody, which
     *  is nearly all of them. */
    val mentionsJson: String? = null,
) {
    companion object {
        /** On the server, and never going to change under us. */
        const val SENT = "sent"

        /** Written before the request goes out, so a message survives being
         *  force-quit between typing and sending. */
        const val PENDING = "pending"

        /** Tried and refused — a 4xx, or retried past the point of hoping. Kept
         *  rather than dropped: a message that vanishes silently is the failure
         *  this whole milestone exists to prevent. */
        const val FAILED = "failed"
    }
}
