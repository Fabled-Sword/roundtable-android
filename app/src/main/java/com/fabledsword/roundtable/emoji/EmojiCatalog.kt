package com.fabledsword.roundtable.emoji

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** One standard emoji: the glyph, and the lowercased Unicode name people search
 *  by. The short field names are the asset's, which is shared byte-for-byte with
 *  the web (`frontend/src/assets/emoji-data.json`) so both clients can find the
 *  same emoji by the same word. */
@Serializable
data class UnicodeEmoji(
    @SerialName("e") val glyph: String,
    @SerialName("n") val name: String,
)

/**
 * Every standard emoji, read from the bundled asset the first time somebody
 * searches.
 *
 * Lazily and off the main thread, because it is ~90KB of JSON that most sessions
 * never open a picker at all — paying for it at startup would be a tax on
 * everybody for a feature used by a few.
 */
@Singleton
class EmojiCatalog @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var cache: List<UnicodeEmoji>? = null

    /** Fails soft to an empty catalogue: a picker with no standard emoji still
     *  offers recents and this instance's custom ones, which is a degraded
     *  picker rather than a crash on a decoration. */
    suspend fun all(): List<UnicodeEmoji> {
        cache?.let { return it }
        val parsed = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(ASSET).bufferedReader().use { it.readText() }
            }.mapCatching { JSON.decodeFromString<List<UnicodeEmoji>>(it) }.getOrDefault(emptyList())
        }
        cache = parsed
        return parsed
    }

    private companion object {
        const val ASSET = "emoji-data.json"
        val JSON = Json { ignoreUnknownKeys = true }
    }
}

/** What the picker shows before anybody types — a small curated set, the same
 *  one the web opens with. */
val COMMON_EMOJI = listOf(
    "👍", "👎", "❤️", "🔥", "🎉", "😂", "😅", "🥳", "😍", "🤔",
    "👀", "🙏", "💯", "✅", "❌", "🚀", "⭐", "💡", "👏", "🤝",
)
