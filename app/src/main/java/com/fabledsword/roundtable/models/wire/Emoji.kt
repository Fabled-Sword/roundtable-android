package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.Serializable

/** An admin-added emoji. Used anywhere an emoji can be, as the token
 *  `:shortcode:` — reactions store that plain string, and message bodies carry
 *  it inline. Resolving it to [url] is the CLIENT's job: the server deliberately
 *  never renders shortcodes into HTML (`CustomEmoji`'s own docstring says so). */
@Serializable
data class CustomEmoji(
    val id: String,
    val shortcode: String,
    val name: String = "",
    // Server-relative, e.g. "/media/emoji/partyblob.webp".
    val url: String,
    val animated: Boolean = false,
)

/** GET /api/emoji response — the whole registry, unpaginated. */
@Serializable
data class EmojiRegistry(val items: List<CustomEmoji> = emptyList())
