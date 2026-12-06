package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.ChatRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The three captions presence produces, computed together because they all read
 *  the same message list. */
data class PresenceLabels(
    val typing: String? = null,
    val seen: String? = null,
    val lastOwnMessageId: String? = null,
)

/**
 * Who is typing, who has read how far, and which message the "Seen" marker
 * hangs under.
 *
 * These are inputs to the room's captions rather than UI state of their own —
 * receipts and typing peers change constantly and only matter once folded into
 * a label. Holding them here keeps that churn out of the ViewModel's state and
 * off its function budget; the pure folding lives in ChatFormat.kt and stays
 * testable.
 */
class RoomPresence {
    /** The room's members and kind, which "Seen" needs. Set once loaded. */
    var room: ChatRoom? = null

    private val receipts = mutableMapOf<String, String>()
    private val typing = mutableMapOf<String, Job>()
    private var lastTypingSent = 0L

    fun seedReceipts(seed: Map<String, String>) {
        receipts.putAll(seed)
    }

    fun recordReceipt(userId: String, lastReadAt: String) {
        receipts[userId] = lastReadAt
    }

    /**
     * Whether a typing ping is due, given [now] in millis. Throttled below the
     * receiver's TTL so the caption stays alive without a frame per keystroke.
     * Records the send, so calling it IS the decision.
     */
    fun shouldSendTyping(now: Long): Boolean {
        if (now - lastTypingSent < TYPING_THROTTLE_MS) return false
        lastTypingSent = now
        return true
    }

    /** Register (or refresh) a typing peer, expiring it after the TTL. [onChange]
     *  fires both times, because the caption changes on arrival and on expiry. */
    fun track(userId: String, scope: CoroutineScope, onChange: () -> Unit) {
        typing.remove(userId)?.cancel()
        typing[userId] = scope.launch {
            delay(TYPING_TTL_MS)
            typing.remove(userId)
            onChange()
        }
        onChange()
    }

    fun labels(messages: List<ChatMessage>, selfId: String?): PresenceLabels {
        val names = typing.keys.mapNotNull { id ->
            room?.members?.firstOrNull { it.id == id }?.let { it.displayName.ifBlank { "@${it.handle}" } }
        }
        return PresenceLabels(
            typing = typingLabelFrom(names),
            seen = seenLabel(room, messages, receipts, selfId),
            lastOwnMessageId = lastOwnMessageId(messages, selfId),
        )
    }

    private companion object {
        const val TYPING_TTL_MS = 4_000L
        const val TYPING_THROTTLE_MS = 3_000L
    }
}
