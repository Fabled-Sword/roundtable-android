package com.fabledsword.roundtable.chat

import com.fabledsword.roundtable.models.wire.MentionItem

// Turning what somebody typed into what they meant.
//
// THE MODEL: mentions are matched by LABEL at send time, not tracked by offset
// while typing. The obvious design — remember each chosen mention's character
// range — is wrong the moment anyone edits earlier in the line, and every
// offset after the edit is silently off by one. Instead the composer remembers
// only WHICH people and roles were chosen, and the doc builder re-finds them in
// the final text.
//
// The consequences are the design, not accidents:
//
//  * Editing around a mention keeps it. Breaking the label itself unmakes it,
//    which is what somebody deleting half a name is asking for.
//  * Typing `@Ana` by hand, without picking her, sends plain text. That is the
//    safe direction: a ping nobody chose is worse than one that needed a tap.
//  * Two members with one display name collapse to whoever was picked last.
//    Rare, recoverable, and the alternative is offset-tracking.

/** Characters that may appear INSIDE a mention token as it is being typed. A
 *  space can too — display names have them — but only up to the caret, which is
 *  what [mentionQuery] bounds it by. */
private fun isTokenChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c == '-' || c == ' '

/**
 * The `@…` being typed at [caret], or null if the caret isn't in one.
 *
 * Returns the text AFTER the `@`, which is what the search endpoint wants.
 * Empty when the caret sits just past a bare `@` — the picker treats that as
 * "nothing to search yet" rather than "no mention here", so the dropdown opens
 * on the first typed letter rather than making people guess it exists.
 */
fun mentionQuery(text: String, caret: Int): String? {
    if (caret < 0 || caret > text.length) return null
    var i = caret - 1
    while (i >= 0 && isTokenChar(text[i])) {
        // A run of spaces means the person moved on to a new sentence; a name
        // has single spaces in it, not double. Walked off the start deliberately,
        // because "no token here" is the same answer either way.
        if (text[i] == ' ' && i > 0 && text[i - 1] == ' ') {
            i = -1
            break
        }
        i--
    }
    val opens = i >= 0 && text[i] == '@'
    // `a@b` is an email, not a mention.
    val standalone = opens && (i == 0 || !text[i - 1].isLetterOrDigit())
    return if (standalone) text.substring(i + 1, caret) else null
}

/**
 * Replace the `@…` at [caret] with [label], and say where the caret goes.
 *
 * A trailing space is added because the next thing a person types is a word,
 * and because it closes the token — without it the picker would still consider
 * the caret to be inside a mention it has already resolved.
 */
fun applyMention(text: String, caret: Int, label: String): Pair<String, Int> {
    val query = mentionQuery(text, caret) ?: return text to caret
    val start = caret - query.length - 1
    val inserted = "@$label "
    return text.substring(0, start) + inserted + text.substring(caret) to start + inserted.length
}

/**
 * Every stretch of [text] that is a mention of something in [chosen].
 *
 * Longest label first, so `@Ana Marie` wins over `@Ana` when both were picked.
 * A match only counts when the character after it is not part of a word —
 * otherwise `@Ana` would light up inside `@Anabelle`.
 */
fun mentionRuns(text: String, chosen: Collection<MentionItem>): List<MentionRun> {
    if (chosen.isEmpty()) return emptyList()
    val byLength = chosen.sortedByDescending { it.label.length }
    val runs = mutableListOf<MentionRun>()
    var i = 0
    while (i < text.length) {
        if (text[i] == '@') {
            val match = byLength.firstOrNull { item ->
                val end = i + 1 + item.label.length
                end <= text.length &&
                    text.regionMatches(i + 1, item.label, 0, item.label.length) &&
                    (end == text.length || !text[end].isLetterOrDigit())
            }
            if (match != null) {
                val end = i + 1 + match.label.length
                runs.add(MentionRun(i, end, match))
                i = end
                continue
            }
        }
        i++
    }
    return runs
}
