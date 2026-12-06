package com.fabledsword.roundtable.emoji

/**
 * Which six emoji the quick row offers, and how that list moves.
 *
 * Few slots, so each one is a real touch target, and ordered by USE, so the
 * ones a person actually reaches for drift to the front.
 *
 * Most-recent-first rather than most-frequent: the six most recently used,
 * because recency is the rule that responds to a change of habit inside a day.
 * Note the web's `utils/reactionQuick.ts` still ranks by FREQUENCY over three
 * slots — a deliberate difference, not drift, and the one place these two
 * clients are allowed to disagree about reactions.
 */

/** Six. Enough that the common answer is nearly always on the row, few enough
 *  that each one can be a 48dp target on the narrowest phone. */
const val QUICK_SLOTS = 6

/**
 * What the row shows before anybody has reacted to anything, and what it pads
 * itself with afterwards.
 *
 * A seeded row rather than an empty one: a new member has no history, and six
 * blank slots would teach them the feature doesn't work.
 */
val DEFAULT_QUICK = listOf("👍", "❤️", "😂", "🎉", "🙏", "🔥")

/**
 * The row, given what this member has reached for — newest first.
 *
 * Padded from [DEFAULT_QUICK] so the row is always full and always the same
 * length: a row that grows from one to six as somebody uses the app is a set of
 * controls that move under their thumb.
 */
fun quickReactions(recent: List<String>, slots: Int = QUICK_SLOTS): List<String> {
    val out = LinkedHashSet<String>()
    for (token in recent + DEFAULT_QUICK) {
        if (out.size >= slots) break
        out += token
    }
    return out.toList()
}

/**
 * [recent] with [token] moved to the front.
 *
 * Deduplicated, so reaching for the same emoji twice promotes it rather than
 * filling the list with copies. Capped well above [QUICK_SLOTS]: the tail is
 * what the row falls back to when the front changes, and throwing it away at
 * exactly six would mean a single unusual reaction permanently evicted a
 * habit.
 */
fun withUse(recent: List<String>, token: String, cap: Int = RECENT_CAP): List<String> {
    if (token.isBlank()) return recent
    return (listOf(token) + recent.filterNot { it == token }).take(cap)
}

private const val RECENT_CAP = 24
