package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.ReactionSummary

/**
 * Optimistically toggles the current user's [emoji] reaction over [reactions],
 * returning the updated list before the server confirms. When not currently
 * reacted it adds the reaction (or bumps its count and sets you=true); otherwise
 * it removes it (decrement + you=false, dropping the entry at zero). The server
 * response later replaces this with the authoritative summary.
 */
fun toggleReactionLocally(
    reactions: List<ReactionSummary>,
    emoji: String,
): List<ReactionSummary> {
    val existing = reactions.firstOrNull { it.emoji == emoji }
        ?: return reactions + ReactionSummary(emoji = emoji, count = 1, you = true)
    return if (existing.you) {
        reactions.mapNotNull { r ->
            when {
                r.emoji != emoji -> r
                r.count <= 1 -> null
                else -> r.copy(count = r.count - 1, you = false)
            }
        }
    } else {
        reactions.map { r -> if (r.emoji == emoji) r.copy(count = r.count + 1, you = true) else r }
    }
}
