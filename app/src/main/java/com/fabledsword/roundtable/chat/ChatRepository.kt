package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.api.ChatApi
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import com.fabledsword.roundtable.models.wire.EditMessageRequest
import com.fabledsword.roundtable.models.wire.MentionItem
import com.fabledsword.roundtable.models.wire.MessagesPage
import com.fabledsword.roundtable.models.wire.PinMessageRequest
import com.fabledsword.roundtable.models.wire.PollDraft
import com.fabledsword.roundtable.models.wire.SendMessageRequest
import com.fabledsword.roundtable.util.composeBodyJson
import com.fabledsword.roundtable.util.editedBodyJson
import kotlinx.serialization.json.JsonObject
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reads chat rooms + message history over REST. Realtime updates (P4.2) layer a
 *  WebSocket on top; the durable reads live here. */
@Singleton
class ChatRepository @Inject constructor(retrofit: Retrofit) {
    private val api: ChatApi = retrofit.create()

    suspend fun rooms(): List<ChatRoom> = api.rooms().items

    suspend fun messages(roomId: String, cursor: String?, until: String? = null): MessagesPage =
        api.messages(roomId, cursor, until)

    /** Send [text] to [roomId] (optionally replying to [replyToId], optionally
     *  asking [poll]); returns the created message. Text is packaged as the
     *  server's TipTap body_json. A message carrying a poll comes back pinned —
     *  the server does that, so the pinned rail must be refreshed after. */
    suspend fun send(
        roomId: String,
        text: String,
        replyToId: String? = null,
        poll: PollDraft? = null,
        imageMediaIds: List<String> = emptyList(),
        fileMediaIds: List<String> = emptyList(),
        mentions: Collection<MentionItem> = emptyList(),
        clientId: String? = null,
        // Forwarding somebody's message into this room. An ID only: the server
        // fills in who said it, where, when and the words, from the row.
        forwardMessageId: String? = null,
        // A reply on this post, promoted from [roomId], rather than a message in
        // the channel. It lives on the post and never shows in the channel.
        threadPostId: String? = null,
    ): ChatMessage = api.send(
        roomId,
        SendMessageRequest(
            bodyJson = composeBodyJson(text, imageMediaIds, fileMediaIds, mentions, forwardMessageId),
            replyToId = replyToId,
            poll = poll,
            clientId = clientId,
            threadPostId = threadPostId,
        ),
    )

    /** Messages currently pinned in [roomId], newest pin first. */
    suspend fun pinned(roomId: String): List<ChatMessage> = api.pinned(roomId).items

    /** Live replies quoting [messageId], oldest first. One level deep: a reply to
     *  a reply is a first-class message in the timeline, so nothing is hidden by
     *  not recursing. */
    suspend fun replies(messageId: String): List<ChatMessage> = api.replies(messageId).items

    suspend fun markRead(roomId: String) = api.markRead(roomId)

    /** Other members' read-up-to markers for [roomId] (user id → ISO timestamp,
     *  self excluded); seeds the "Seen" label at open time. */
    suspend fun receipts(roomId: String): Map<String, String> = api.receipts(roomId).receipts

    /**
     * Edit [original] to new [text] (own messages only); returns the updated message.
     *
     * The whole message goes, not just its words — so the ORIGINAL document is
     * needed, or its pictures and files are replaced by nothing. See
     * util/EditedBody.kt.
     */
    suspend fun edit(
        original: ChatMessage,
        text: String,
        mentions: Collection<MentionItem> = emptyList(),
    ): ChatMessage =
        api.edit(
            original.id,
            EditMessageRequest(bodyJson = editedBodyJson(original.bodyJson, text, mentions)),
        )

    /**
     * Replace [messageId]'s body with [bodyJson] exactly (own messages only).
     *
     * For changes made TO the document rather than to its words — covering a
     * picture, say. Going through the text path for that would rebuild the
     * paragraphs from a flattened string to alter one attribute, which is
     * precisely the loss 2771 was about.
     */
    suspend fun editDoc(messageId: String, bodyJson: JsonObject): ChatMessage =
        api.edit(messageId, EditMessageRequest(bodyJson = bodyJson))

    /** Soft-delete [messageId] (own messages only). */
    suspend fun delete(messageId: String) = api.delete(messageId)

    /** Pin or unpin [messageId] (moderators only); returns the updated message. */
    suspend fun pin(messageId: String, pinned: Boolean): ChatMessage =
        api.pin(messageId, PinMessageRequest(pinned = pinned))
}
