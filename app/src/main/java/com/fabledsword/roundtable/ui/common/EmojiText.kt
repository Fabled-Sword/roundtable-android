package com.fabledsword.roundtable.ui.common

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isUnspecified
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.fabledsword.roundtable.models.wire.CustomEmoji

/**
 * The custom-emoji registry, shortcode → emoji, provided once by the app shell.
 *
 * A composition local rather than a parameter because a `:shortcode:` can appear
 * anywhere text does — a reaction chip, a message body, a room preview — and
 * threading a map through every one of those would be worse than the drift it
 * prevents. Empty until the registry loads, which renders the shortcode as
 * plain text: legible, and self-correcting a moment later.
 */
val LocalEmojiRegistry = compositionLocalOf { emptyMap<String, CustomEmoji>() }

private val SHORTCODE = Regex(":([a-z0-9_]{2,30}):")

/**
 * One emoji token, as a reaction stores it: either a unicode glyph or
 * `:shortcode:`.
 *
 * An unknown shortcode falls through to its own text. That is the honest
 * failure — an emoji an admin deleted still has reactions pointing at it, and
 * `:partyblob:` says what was there where a blank or a broken-image box would
 * not.
 */
@Composable
fun EmojiToken(token: String, size: Dp = 18.dp, color: Color = Color.Unspecified) {
    val custom = SHORTCODE.matchEntire(token)?.let { LocalEmojiRegistry.current[it.groupValues[1]] }
    if (custom == null) {
        Text(text = token, color = color)
        return
    }
    AsyncImage(
        model = custom.url,
        contentDescription = custom.name.ifBlank { custom.shortcode },
        modifier = Modifier.size(size),
    )
}

/**
 * Text that may contain `:shortcode:` tokens inline, each known one rendered as
 * its image.
 *
 * Inline content rather than a substitution, because a shortcode sits *inside* a
 * sentence — "that plan is :partyblob: good" — so the words around it have to
 * keep flowing and wrapping normally.
 */
@Composable
fun EmojiText(
    text: AnnotatedString,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier,
) {
    val registry = LocalEmojiRegistry.current
    val (body, codes) = remember(text, registry) { splitOnEmoji(text, registry) }
    // An emoji-only message renders large. Done by overriding the style's font
    // size rather than by a separate path, so the unicode glyphs and the inline
    // custom images grow together — the inline size is derived from it below.
    val jumbo = remember(text, registry) { jumboEmojiCount(text.text, registry) != null }
    val effective = if (jumbo) style.copy(fontSize = JUMBO_SIZE, lineHeight = TextUnit.Unspecified) else style
    val size = when {
        jumbo -> JUMBO_SIZE
        style.fontSize.isUnspecified -> DEFAULT_EMOJI
        else -> style.fontSize
    }
    val inline = codes.associateWith { code ->
        val emoji = registry.getValue(code)
        InlineTextContent(
            Placeholder(size, size, PlaceholderVerticalAlign.TextCenter),
        ) {
            AsyncImage(
                model = emoji.url,
                contentDescription = emoji.name.ifBlank { emoji.shortcode },
                modifier = Modifier.size(size.value.dp),
            )
        }
    }
    Text(
        text = body,
        style = effective,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        inlineContent = inline,
        modifier = modifier,
    )
}

/**
 * Replaces each KNOWN shortcode in [text] with an inline-content placeholder,
 * returning the rewritten string and the shortcodes it used.
 *
 * Pure, so the scan runs once per (text, registry) rather than every
 * recomposition — and so it is testable without a composition.
 */
internal fun splitOnEmoji(
    text: AnnotatedString,
    registry: Map<String, CustomEmoji>,
): Pair<AnnotatedString, List<String>> {
    val hits = SHORTCODE.findAll(text.text)
        .filter { registry.containsKey(it.groupValues[1]) }
        .toList()
    if (hits.isEmpty()) return text to emptyList()

    val built = buildAnnotatedString {
        var cursor = 0
        for (hit in hits) {
            // Sub-ranges rather than raw text: a shortcode can sit inside a link
            // or a bold run, and those spans have to survive the rewrite.
            append(text.subSequence(cursor, hit.range.first))
            appendInlineContent(hit.groupValues[1], hit.value)
            cursor = hit.range.last + 1
        }
        append(text.subSequence(cursor, text.length))
    }
    return built to hits.map { it.groupValues[1] }.distinct()
}

private val DEFAULT_EMOJI = 14.sp

/**
 * How many emoji a message may be and still render large.
 *
 * Small on purpose: the point is a single expressive reply, and past a handful
 * a jumbo row is a wall rather than a gesture. Anything longer falls back to
 * body size, which is also what stops a wall of thirty from being possible.
 */
private const val JUMBO_MAX = 5

private val JUMBO_SIZE = 34.sp

/**
 * How many emoji [text] is, if it is emoji and nothing else — otherwise null.
 *
 * This is the "sending an emoji as the whole message" case: an emoji-only
 * message renders large, the way Slack and iMessage do it. Whitespace doesn't
 * count against it; a single letter does.
 *
 * An UNKNOWN `:shortcode:` disqualifies the message, and correctly so — it
 * renders as its own text, so the message isn't emoji-only, it's text.
 */
internal fun jumboEmojiCount(text: String, registry: Map<String, CustomEmoji>): Int? {
    val known = SHORTCODE.findAll(text).filter { registry.containsKey(it.groupValues[1]) }.toList()
    var count = known.size
    // Everything the shortcodes didn't claim has to be emoji or whitespace.
    val rest = StringBuilder(text)
    for (hit in known.asReversed()) rest.delete(hit.range.first, hit.range.last + 1)

    var afterJoiner = false
    var regionals = 0
    var i = 0
    while (i < rest.length) {
        val cp = rest.codePointAt(i)
        i += Character.charCount(cp)
        if (Character.isWhitespace(cp)) {
            afterJoiner = false
            continue
        }
        if (!isEmojiCodePoint(cp)) return null
        when {
            // A joiner or modifier extends the emoji before it. Without this a
            // skin-toned wave is two things and a family is four.
            isEmojiExtender(cp) -> afterJoiner = cp == ZWJ
            // The half after a ZWJ belongs to the emoji that started before it.
            afterJoiner -> afterJoiner = false
            // A flag is a PAIR of regional indicators — count every other one.
            cp in REGIONAL_INDICATORS -> {
                regionals++
                if (regionals % 2 == 1) count++
            }
            else -> count++
        }
    }
    return count.takeIf { it in 1..JUMBO_MAX }
}

private fun isEmojiExtender(cp: Int): Boolean =
    cp == ZWJ || cp == VARIATION_16 || cp == VARIATION_15 || cp in SKIN_TONES

private fun isEmojiCodePoint(cp: Int): Boolean = when {
    isEmojiExtender(cp) -> true
    // Flags are pairs of regional indicators; keycaps end in a combining mark.
    cp in REGIONAL_INDICATORS || cp == COMBINING_KEYCAP -> true
    else -> Character.getType(cp) == Character.OTHER_SYMBOL.toInt()
}

private const val ZWJ = 0x200D
private const val VARIATION_15 = 0xFE0E
private const val VARIATION_16 = 0xFE0F
private const val COMBINING_KEYCAP = 0x20E3
private val SKIN_TONES = 0x1F3FB..0x1F3FF
private val REGIONAL_INDICATORS = 0x1F1E6..0x1F1FF
