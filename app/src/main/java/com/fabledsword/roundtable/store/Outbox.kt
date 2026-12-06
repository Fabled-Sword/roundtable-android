package com.fabledsword.roundtable.store

import androidx.core.net.toUri
import com.fabledsword.roundtable.chat.ChatRepository
import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.backoffMillis
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.media.MediaRepository
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.MentionItem
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Messages this device owes the server.
 *
 * **A send is not finished until the server says so.** The composer does not
 * wait for that: the message is written to disk first, the draft clears, and
 * this hands it over whenever it can — now, on the next reconnect, or after a
 * restart. Nothing typed is lost to a lift, a tunnel, or a force-quit.
 *
 * **Retrying is safe because the message carries its own id.** A request that
 * times out may or may not have been committed; without the key the only options
 * are risking a duplicate or dropping the message. With it, a retry returns
 * whatever the first attempt created (migration `0066`).
 *
 * **Order is preserved.** Sends are attempted oldest-first and stop at the first
 * transient failure, so a reply cannot overtake the message it answers.
 *
 * **Reconnecting interrupts the wait.** A backoff sleep is cancelled rather than
 * served out when the socket comes back, so a queue drains the moment the server
 * is reachable instead of finishing a wait earned while it wasn't.
 */
@Singleton
class Outbox @Inject constructor(
    private val store: MessageStore,
    private val chat: ChatRepository,
    private val media: MediaRepository,
    private val uploads: PendingUploads,
    private val json: Json,
    realtime: RealtimeClient,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val sentFlow = MutableSharedFlow<ChatMessage>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Messages that have just landed, carrying the server's copy. A room
     *  collects this to swap its pending entry for the real one. */
    val sent: SharedFlow<ChatMessage> = sentFlow.asSharedFlow()

    private val failedFlow = MutableSharedFlow<String>(
        extraBufferCapacity = BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Client ids the server refused outright, so a room can mark them rather
     *  than leave them looking like they are still on their way. */
    val failed: SharedFlow<String> = failedFlow.asSharedFlow()

    @Volatile
    private var pump: Job? = null

    init {
        scope.launch {
            // Reconnecting is the signal worth acting on — it means the server
            // answered a moment ago, which is more than the OS can tell us. It
            // restarts rather than nudges, so a pass asleep on a five-minute
            // backoff wakes immediately and starts counting again from zero.
            realtime.connected.collect { up -> if (up) restart() }
        }
        // And on start, for whatever a previous run left behind.
        kick()
    }

    /** Try the queue. A pass already running is left alone: it re-reads the
     *  queue each time round, so it will pick up anything written since. */
    @Synchronized
    fun kick() {
        if (pump?.isActive == true) return
        pump = scope.launch { drain() }
    }

    /** Try the queue now, abandoning any wait in progress. */
    @Synchronized
    private fun restart() {
        pump?.cancel()
        pump = scope.launch { drain() }
    }

    private suspend fun drain() {
        var attempt = 0
        while (true) {
            val next = runCatching { store.pending() }.getOrDefault(emptyList()).firstOrNull() ?: return
            when (deliver(next)) {
                Outcome.SENT, Outcome.GAVE_UP -> attempt = 0
                // Stop at the first transient failure rather than working down
                // the queue: whatever stopped this one stops the next, and a
                // reply must not land before what it answers.
                Outcome.RETRY -> {
                    delay(backoffMillis(attempt))
                    attempt++
                }
            }
        }
    }

    private suspend fun deliver(row: MessageEntity): Outcome {
        // A pending row with no client id predates the key or was written wrong;
        // it cannot be sent safely, because a retry would have no way to avoid
        // duplicating it. Drop rather than risk posting twice.
        val clientId = row.clientId
        if (clientId == null) {
            store.drop(row.key)
            return Outcome.GAVE_UP
        }
        return runCatching { upload(row) }.fold(
            onSuccess = { ready -> deliverReady(ready, clientId) },
            onFailure = { error -> if (isPermanent(error)) giveUp(row, clientId) else Outcome.RETRY },
        )
    }

    /** The server said no. The row is marked rather than retried, so it stops
     *  holding back every message queued behind it. */
    private suspend fun giveUp(row: MessageEntity, clientId: String): Outcome {
        store.markFailed(row)
        // The copy stays. A failed message can still be looked at, and deleting
        // the picture out from under it would leave a row referring to nothing.
        failedFlow.tryEmit(clientId)
        return Outcome.GAVE_UP
    }

    private suspend fun deliverReady(ready: MessageEntity, clientId: String): Outcome {
        val row = ready
        // The same asset id goes in one list or the other; which one is what
        // decides whether the body gets an `image` node or a `fileAttachment`,
        // and so whether it renders as a picture or as a download.
        val asset = listOfNotNull(ready.mediaId)
        val isFile = ready.localFileName != null
        return runCatching {
            chat.send(
                roomId = ready.roomId,
                text = ready.bodyText.orEmpty(),
                replyToId = ready.replyToId,
                imageMediaIds = if (isFile) emptyList() else asset,
                fileMediaIds = if (isFile) asset else emptyList(),
                // Decoded here rather than held in memory: this send can be a
                // reboot after the message was typed. A row that will not decode
                // sends as plain text, which is a message without its pings
                // rather than a message that never goes.
                mentions = ready.mentionsJson?.let { raw ->
                    runCatching { json.decodeFromString(MENTIONS, raw) }.getOrDefault(emptyList())
                }.orEmpty(),
                clientId = clientId,
            )
        }.fold(
            onSuccess = { message ->
                // Rewritten under its server key; the pending row keyed by the
                // client id goes with it, so the transcript shows one message.
                store.putServerMessages(row.roomId, listOf(message))
                uploads.discard(clientId)
                sentFlow.tryEmit(message)
                Outcome.SENT
            },
            onFailure = { error -> if (isPermanent(error)) giveUp(row, clientId) else Outcome.RETRY },
        )
    }

    /**
     * The first half of an attachment send, or a no-op for text.
     *
     * **Uploading is not idempotent**, so the asset id is written down the
     * moment it exists. Upload succeeds, send fails, retry — without that the
     * retry uploads the same attachment again and leaves an orphan on the server
     * every time round. With it, a retry resumes at the step that failed.
     *
     * Throws when the upload does not get through; the caller sorts a refusal
     * (too large, a kind this instance does not take) from a reason to wait,
     * exactly as it does for the send.
     */
    private suspend fun upload(row: MessageEntity): MessageEntity {
        val needed = row.localImage.takeIf { row.mediaId == null }
            ?: return row
        // A file has to be uploaded AS a file and under its own name — the
        // server picks its validator from `kind` and reads the extension off the
        // name. A picture sends neither and is re-encoded from the bytes.
        val asset = media.upload(
            needed.toUri(),
            kind = row.localFileName?.let { FILE_KIND },
            filename = row.localFileName,
        )
        store.markUploaded(row, asset.id)
        return row.copy(mediaId = asset.id)
    }

    private enum class Outcome { SENT, RETRY, GAVE_UP }

    private companion object {
        private val MENTIONS = ListSerializer(MentionItem.serializer())

        const val BUFFER = 32

        /** The server's own word for it (media/routes.py). */
        const val FILE_KIND = "file"
    }
}

/**
 * Is this refusal final, or worth trying again?
 *
 * **A timeout is not a failure**, and that distinction is the whole point of the
 * client id: the request may well have been committed, and retrying with the key
 * settles it either way. So anything that is not a considered "no" is retried —
 * every transport error, every 5xx.
 *
 * A 4xx *is* a considered no: no longer a member of the room, a body the server
 * won't take. Retrying one forever is a queue that never drains while its owner
 * watches a message sit there. The exceptions are the two codes that explicitly
 * mean "later" rather than "no" — 408 and 429.
 */
internal fun isPermanent(error: Throwable): Boolean {
    val code = (error as? HttpException)?.code() ?: return false
    return code in CLIENT_ERRORS && code !in RETRYABLE_CLIENT_ERRORS
}

private val CLIENT_ERRORS = 400..499
private val RETRYABLE_CLIENT_ERRORS = setOf(408, 429)
