package com.fabledsword.roundtable.share

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Something another app shared with Roundtable: words, a picture, or both. */
data class SharedContent(val text: String?, val uri: String?, val isImage: Boolean)

/**
 * Carries a share from the system's share sheet to a conversation's composer.
 *
 * Two steps, because the member chooses in between:
 * 1. MainActivity [receive]s the share; the app shows "Share to…" while one is
 *    [pending].
 * 2. Picking a conversation [deliver]s it there, and that room's composer
 *    [take]s it as a draft. Nothing is sent until the member sends it, with a
 *    caption if they like, exactly as if they had typed and attached it.
 */
@Singleton
class ShareInbox @Inject constructor() {
    private val waiting = MutableStateFlow<SharedContent?>(null)
    private val handedOver = ConcurrentHashMap<String, SharedContent>()

    val pending: StateFlow<SharedContent?> = waiting.asStateFlow()

    fun receive(content: SharedContent) {
        waiting.value = content
    }

    /** They closed "Share to…" without choosing: the share is dropped. */
    fun dismiss() {
        waiting.value = null
    }

    fun deliver(roomId: String) {
        waiting.value?.let { handedOver[roomId] = it }
        waiting.value = null
    }

    /** The share handed to [roomId], once: a room opened again later starts clean. */
    fun take(roomId: String): SharedContent? = handedOver.remove(roomId)
}

/**
 * What a share intent carries, or null when it is not a share or carries
 * nothing usable. A link arrives as text; some apps put a page's title in the
 * subject, which is kept on the line above when the text does not repeat it.
 */
fun sharedContent(intent: Intent?): SharedContent? {
    if (intent?.action != Intent.ACTION_SEND) return null
    val body = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.takeIf { it.isNotEmpty() }
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()?.takeIf { it.isNotEmpty() }
    val text = if (subject != null && body != null && subject !in body) "$subject\n$body" else body ?: subject
    val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.toString()
    val isImage = intent.type?.startsWith("image/") == true
    return if (text == null && uri == null) null else SharedContent(text, uri, isImage)
}
