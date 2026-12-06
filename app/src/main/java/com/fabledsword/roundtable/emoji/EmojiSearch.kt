package com.fabledsword.roundtable.emoji

import com.fabledsword.roundtable.models.wire.CustomEmoji

/*
 * Finding an emoji by name — the twin of the web's `searchEmoji` in
 * utils/emojiData.ts, over the same asset, so the same word finds the same
 * emoji on both clients.
 */

/**
 * Standard emoji whose name matches [query].
 *
 * Names that START with the query come first. Searching "smile" should lead
 * with `smile` and `smiling face`, not with `beaming face with smiling eyes` —
 * a substring match alone buries the obvious answer under everything that
 * merely mentions the word.
 *
 * An empty query finds NOTHING rather than everything: the picker shows a
 * curated set when nobody has typed, and three thousand glyphs is not a result.
 */
fun searchEmoji(all: List<UnicodeEmoji>, query: String, limit: Int = SEARCH_LIMIT): List<UnicodeEmoji> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val starts = mutableListOf<UnicodeEmoji>()
    val contains = mutableListOf<UnicodeEmoji>()
    for (item in all) {
        when (item.name.indexOf(q)) {
            0 -> starts += item
            -1 -> Unit
            else -> contains += item
        }
        if (starts.size >= limit) break
    }
    return (starts + contains).take(limit)
}

/**
 * This instance's own emoji whose shortcode or name matches [query].
 *
 * Unlike [searchEmoji], an empty query returns them ALL — a server's custom set
 * is small and is the thing a member most wants to browse, so hiding it behind
 * a guess at its name would be hiding the only emoji here that are theirs.
 */
fun searchCustom(all: Collection<CustomEmoji>, query: String): List<CustomEmoji> {
    val q = query.trim().lowercase()
    val matches = if (q.isEmpty()) {
        all.toList()
    } else {
        all.filter { q in it.shortcode.lowercase() || q in it.name.lowercase() }
    }
    return matches.sortedBy { it.shortcode }
}

private const val SEARCH_LIMIT = 48
