package com.fabledsword.roundtable.util

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.text.HtmlCompat

/**
 * Absolute URL for a server media path. Paths already rooted at "/" are used
 * verbatim; bare keys resolve under "/media/" — mirrors the web client's rule.
 *
 * Built against the REAL host rather than the Retrofit placeholder, and that is
 * deliberate: Coil keys its memory and disk cache on the URL string it is
 * handed, so a placeholder here would let one cache entry serve two different
 * servers to somebody who switches instances. The session still rides along —
 * AuthCookieInterceptor treats the live base URL's host as ours too, which is
 * what keeps these loading now that `/media/` is behind auth.
 */
fun mediaUrl(baseUrl: String?, path: String?): String? {
    if (baseUrl.isNullOrBlank() || path.isNullOrBlank()) return null
    val base = baseUrl.trimEnd('/')
    return when {
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("/") -> "$base$path"
        else -> "$base/media/$path"
    }
}

/** Largest available image rendition (renditions are keyed by pixel width). */
fun bestRendition(renditions: Map<String, String>?): String? {
    if (renditions.isNullOrEmpty()) return null
    return renditions.maxByOrNull { it.key.toIntOrNull() ?: 0 }?.value
}

/** Smallest rendition at least [want] px wide, else the largest there is.
 *
 *  A gallery thumbnail wants ~320px, not the 1600 [bestRendition] hands back —
 *  a grid of full-size images is a lot of bytes for tiles a finger wide. The
 *  fallback matters: a small photo has fewer renditions than a big one, so
 *  asking for a size it never had has to degrade rather than come back empty. */
fun renditionAtLeast(renditions: Map<String, String>?, want: Int): String? {
    val sizes = renditions?.keys?.mapNotNull { it.toIntOrNull() }?.sorted().orEmpty()
    val pick = sizes.firstOrNull { it >= want } ?: sizes.lastOrNull()
    return pick?.let { renditions?.get(it.toString()) }
}

/** A run of content the author covered, and a covered picture. The web client
 *  renders these blurred behind a class; this one has no cascade to lean on, so
 *  the covering happens to the HTML before it is flattened. */
private val SPOILER_SPAN_RE =
    Regex("""<span class="spoiler"[^>]*>(.*?)</span>""", RegexOption.DOT_MATCHES_ALL)
private val SPOILER_IMG_RE = Regex("""<img\b[^>]*class="spoiler"[^>]*>""")

/** Whether a body holds anything the author covered. */
fun hasSpoiler(html: String): Boolean =
    SPOILER_SPAN_RE.containsMatchIn(html) || SPOILER_IMG_RE.containsMatchIn(html)

/**
 * Replace every covered run with the word `spoiler`.
 *
 * Applied BEFORE `HtmlCompat.fromHtml`, because that flatten drops the class
 * and hands back the hidden words as ordinary text — which is the whole failure
 * this exists to prevent.
 */
fun coverSpoilers(html: String): String = SPOILER_SPAN_RE.replace(html, "spoiler")

/**
 * Render server body_html into a themed [AnnotatedString]: paragraph breaks,
 * bold, italic, underline and links survive; everything else degrades to plain
 * text. Full rich rendering (blockquotes, lists, embeds) comes later.
 *
 * Covered content is covered unless [revealSpoilers] says otherwise. The
 * default is the safe one on purpose: a surface that forgets to ask shows
 * `spoiler`, which is a worse-looking screen and not a broken promise.
 */
fun htmlToAnnotatedString(
    html: String,
    linkColor: Color,
    revealSpoilers: Boolean = false,
): AnnotatedString {
    val source = styleRoleMentions(if (revealSpoilers) html else coverSpoilers(html))
    val spanned: Spanned = HtmlCompat.fromHtml(source, HtmlCompat.FROM_HTML_MODE_COMPACT)
    var end = spanned.length
    while (end > 0 && spanned[end - 1].isWhitespace()) end--
    val text = spanned.subSequence(0, end).toString()
    return buildAnnotatedString {
        append(text)
        for (span in spanned.getSpans(0, end, Any::class.java)) {
            val start = spanned.getSpanStart(span)
            val stop = spanned.getSpanEnd(span).coerceAtMost(end)
            if (start < 0 || stop <= start) continue
            applySpan(span, start, stop, linkColor)
        }
    }
}

/** Plain-text extraction of server body_html — used to seed the composer when
 *  editing a chat message (the wire form carries rendered HTML, not the source
 *  doc), and to flatten a message into a one-line preview. */
fun htmlToPlainText(html: String): String =
    HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trimEnd()

// The server renders inline images (<img src="/media/…">) and link cards
// (<a class="link-card">…host/title/desc…</a>) into body_html. An HTML→text
// flatten turns an <img> into a stray glyph, so it's stripped from the text run
// and the image rendered separately alongside it.
//
// Link cards are pulled out and drawn as cards too (util/LinkCard.kt):
// HtmlCompat drops the spans the structure lives in, so flattened, host, title
// and description would arrive as a single run-on line.
private val INLINE_IMG_RE = Regex("""<img\b[^>]*>""")

/** A body with its inline `<img>` tags removed — the text half of a message
 *  whose images [inlineImageSrcs] renders separately. Link cards stay: a chat
 *  message has no media array to render them from. */
fun stripInlineText(html: String): String = html.replace(INLINE_IMG_RE, "")

private fun AnnotatedString.Builder.applySpan(
    span: Any,
    start: Int,
    end: Int,
    linkColor: Color,
) {
    when (span) {
        is StyleSpan -> when (span.style) {
            Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
            Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
            Typeface.BOLD_ITALIC ->
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                    start,
                    end,
                )
        }
        is UnderlineSpan -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, end)
        // Only role chips produce one of these (see styleRoleMentions) — the
        // server writes no other coloured text into a body.
        is ForegroundColorSpan -> addStyle(SpanStyle(color = Color(span.foregroundColor)), start, end)
        // A LinkAnnotation (not a plain style) so Text renders it tappable; the click
        // opens via LocalUriHandler, which the app installs as a Custom Tab handler.
        is URLSpan ->
            addLink(
                LinkAnnotation.Url(
                    span.url,
                    TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                ),
                start,
                end,
            )
    }
}
