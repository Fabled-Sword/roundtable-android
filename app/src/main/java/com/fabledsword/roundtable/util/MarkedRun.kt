package com.fabledsword.roundtable.util

/** A stretch of text and the inline marks covering it. */
data class MarkedRun(val text: String, val marks: List<String> = emptyList())

/*
 * Turning what somebody typed into the marks the server renders.
 *
 * The web composer gets this free: TipTap's StarterKit ships input rules, so
 * `**bold**` converts as it is typed. The phone had nothing — those same
 * keystrokes were sent literally, so a habit learned at a desk produced a
 * message full of asterisks on every client. That asymmetry is the bug; this is
 * the half that fixes it.
 *
 * `||…||` is Discord's spoiler convention rather than anything Markdown says,
 * because it is what people's fingers already do and the phone had no other way
 * to cover a run of text at all.
 */
private val DELIMITERS = linkedMapOf(
    // Longest first, and `**` before `*`: scanned the other way round, every
    // bold run reads as two empty italics. Insertion order is load-bearing —
    // it is what breaks a tie when two delimiters open at the same index.
    "||" to "spoiler",
    "**" to "bold",
    "~~" to "strike",
    "*" to "italic",
    "`" to "code",
)

/** Split [text] into runs, converting the delimiters above into marks. */
fun markedRuns(text: String): List<MarkedRun> = markedRuns(text, emptyList())

private fun markedRuns(text: String, marks: List<String>): List<MarkedRun> {
    val out = mutableListOf<MarkedRun>()
    var cursor = 0
    while (cursor < text.length) {
        val (open, close, token) = nextPair(text, cursor, marks) ?: break
        val mark = DELIMITERS.getValue(token)
        if (open > cursor) out += MarkedRun(text.substring(cursor, open), marks)
        val inner = text.substring(open + token.length, close)
        // Nothing is marked up inside code — the whole point of it is that the
        // characters are shown as written. Everything else nests, so
        // `||**secret**||` is a covered bold run rather than a literal one.
        out += if (mark == "code") {
            listOf(MarkedRun(inner, marks + mark))
        } else {
            markedRuns(inner, marks + mark)
        }
        cursor = close + token.length
    }
    if (cursor < text.length) out += MarkedRun(text.substring(cursor), marks)
    return out
}

/**
 * The earliest usable delimiter pair at or after [from], as (open, close, token).
 *
 * Written as a chain rather than a loop with three `continue`s in it: each
 * candidate either yields a pair or does not, and saying that once reads better
 * than three ways to give up. `minByOrNull` keeps the first of equal opens,
 * which is what makes DELIMITERS' order decide `**` over `*`.
 *
 * A mark already in [marks] is skipped: its closing delimiter belongs to the run
 * that opened it, not to a new one.
 */
private fun nextPair(text: String, from: Int, marks: List<String>): Triple<Int, Int, String>? =
    DELIMITERS.entries
        .filterNot { it.value in marks }
        .mapNotNull { (token, _) ->
            val open = firstOpener(text, token, from)
            val close = if (open < 0) -1 else firstCloser(text, token, open + token.length)
            // Nothing between the two is two asterisks somebody typed.
            if (open >= 0 && close > open + token.length) Triple(open, close, token) else null
        }
        .minByOrNull { it.first }

/*
 * The rule that keeps arithmetic intact.
 *
 * An opener has to be followed by something that isn't a space, and a closer
 * preceded by one. Without it `3 * 4 * 5` is an italic run around " 4 " — the
 * parser silently eating characters somebody meant literally, which is worse
 * than having no marks at all. Markdown calls these flanking rules; this is the
 * simple form of them, which is enough for one line of chat.
 */
private fun firstOpener(text: String, token: String, from: Int): Int {
    var at = text.indexOf(token, from)
    while (at >= 0 && !opensHere(text, at, token)) at = text.indexOf(token, at + 1)
    return at
}

private fun firstCloser(text: String, token: String, from: Int): Int {
    var at = text.indexOf(token, from)
    while (at >= 0 && !closesHere(text, at)) at = text.indexOf(token, at + 1)
    return at
}

private fun opensHere(text: String, at: Int, token: String): Boolean {
    val after = at + token.length
    return after < text.length && !text[after].isWhitespace()
}

private fun closesHere(text: String, at: Int): Boolean = at > 0 && !text[at - 1].isWhitespace()

/*
 * The other direction: stored HTML back into the delimiters somebody typed.
 *
 * Used when seeding an edit. Without it the phone would gain `**bold**` on the
 * way out and still lose it on the way back in — type it, send it, edit it, and
 * the bold is gone, which is a worse experience than never having had it.
 *
 * The tags mirror posts/render.py's INLINE_MARK_TAGS, plus the spoiler span it
 * wraps outermost.
 */
private val MARK_TAGS = listOf(
    Regex("""<span class="spoiler"[^>]*>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL) to "||",
    Regex("""<strong>(.*?)</strong>""", RegexOption.DOT_MATCHES_ALL) to "**",
    Regex("""<em>(.*?)</em>""", RegexOption.DOT_MATCHES_ALL) to "*",
    Regex("""<s>(.*?)</s>""", RegexOption.DOT_MATCHES_ALL) to "~~",
    Regex("""<code>(.*?)</code>""", RegexOption.DOT_MATCHES_ALL) to "`",
)

/** Put the typed delimiters back, so a body can be flattened to text without
 *  losing what was marked up in it. */
fun withMarkDelimiters(html: String): String {
    var out = html
    for ((pattern, token) in MARK_TAGS) {
        out = pattern.replace(out) { m -> "$token${m.groupValues[1]}$token" }
    }
    return out
}
