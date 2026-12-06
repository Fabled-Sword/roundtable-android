package com.fabledsword.roundtable.emoji

import com.fabledsword.roundtable.api.EmojiApi
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.models.wire.CustomEmoji
import com.fabledsword.roundtable.util.mediaUrl
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The custom-emoji registry, loaded once per session and read app-wide.
 *
 * A custom emoji travels as the bare token `:shortcode:` — in a reaction, and
 * inline in a message body — and nothing server-side turns it into an image.
 * Without this map every one of them renders as literal `:partyblob:`, which is
 * what the app did until now.
 *
 * Absolute URLs are baked in at load time rather than resolved at each render:
 * the base URL is a session fact, and threading it through every leaf composable
 * that might contain an emoji would be worse than resolving once here.
 */
@Singleton
class EmojiRepository @Inject constructor(
    retrofit: Retrofit,
    private val authStore: AuthStore,
) {
    private val api: EmojiApi = retrofit.create()

    private val registry = MutableStateFlow<Map<String, CustomEmoji>>(emptyMap())

    /** Shortcode (bare, no colons) → emoji. Empty until [refresh] lands. */
    val byShortcode: StateFlow<Map<String, CustomEmoji>> = registry.asStateFlow()

    /**
     * Load the registry. Fails soft: an emoji that can't be resolved renders as
     * its own shortcode, which is legible — an error banner because a
     * decoration didn't load would not be.
     */
    suspend fun refresh() {
        val base = authStore.baseUrl.value
        runCatching { api.registry().items }
            .onSuccess { items ->
                registry.value = items.associateBy(
                    keySelector = { it.shortcode },
                    valueTransform = { it.copy(url = mediaUrl(base, it.url) ?: it.url) },
                )
            }
    }

    /**
     * Add one, then reload.
     *
     * Reloading rather than inserting the response: the server names the stored
     * file and may have converted the image, so its row is the truth and a
     * locally-assembled one would differ in exactly the field that renders.
     *
     * Failures are NOT swallowed here, unlike [refresh]. This is somebody's
     * deliberate act with a form still open in front of them — "shortcode taken"
     * and "that isn't an image" are answers they need, not decorations that can
     * quietly not load.
     */
    suspend fun create(bytes: ByteArray, mime: String, shortcode: String, name: String?) {
        val part = MultipartBody.Part.createFormData(
            "file",
            shortcode,
            bytes.toRequestBody(mime.toMediaTypeOrNull()),
        )
        api.create(
            part = part,
            shortcode = shortcode.toPlainPart(),
            name = name?.takeIf { it.isNotBlank() }?.toPlainPart(),
        )
        refresh()
    }

    /** Remove one, then reload. Reactions already pointing at it keep their
     *  `:shortcode:` and fall back to rendering it as text — see EmojiToken. */
    suspend fun delete(id: String) {
        api.delete(id)
        refresh()
    }
}

private fun String.toPlainPart(): RequestBody = toRequestBody("text/plain".toMediaTypeOrNull())
