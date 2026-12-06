package com.fabledsword.roundtable.util

/**
 * Pulling link previews out of a rendered body.
 *
 * The third of these readers, after [BodyAttachment] and [ForwardedCard], and
 * the reason is the same one every time: this client flattens body_html to an
 * AnnotatedString, and `HtmlCompat` knows nothing about the class names the
 * server puts the structure in. It drops every `<span>` and joins the text runs
 * with no separator, so a card arrived as one undifferentiated tappable blob —
 *
 *     youtube.comVelvet Static - The Gentle HumRecorded live in a garage…
 *
 * — host, title and description run together, with the thumbnail drawn far
 * below as though the message had a photo attached.
 *
 * The previous answer to this was to flatten it and accept the blob: *"flattening
 * it to a blue link beats deleting it"* (FeedFormat.kt). It did beat deleting it.
 * It does not beat reading the card back and drawing one.
 *
 * Everything here was written by the SERVER (posts/render.py::_render_card) from
 * its own resolved cache — including the two sizing decisions, `hero` and
 * `embeddable`, which are computed there from the source image's dimensions and
 * the oEmbed allowlist. This file only reads them back, so the two clients agree
 * about a card's shape because they are both told, not because they both guessed.
 *
 * Named for the type rather than the subject because detekt's
 * MatchingDeclarationName requires it.
 */

/**
 * A link preview as the server rendered it.
 *
 * [title] is the only field guaranteed to be non-empty — the renderer falls back
 * to the host, then to the URL itself, so there is always something to draw.
 * [host] and [description] are absent often enough that neither may be assumed.
 */
data class LinkCard(
    val url: String,
    val host: String,
    val title: String,
    val description: String,
    val thumbnailUrl: String?,
    /** The server's layout call: a big image above the text, for links whose
     *  picture is substantial enough to be the content (a video, a large
     *  image). The compact side-thumbnail is the default for articles. */
    val hero: Boolean,
    /** This link has a sandboxed player behind it. Draws a play affordance;
     *  the tap still opens the link, since this client has nowhere to put an
     *  inline player the way the web does. */
    val embeddable: Boolean,
)

private val CARD_RE = Regex(
    """<a\b[^>]*\bclass="link-card[^"]*"[^>]*>(.*?)</a>""",
    RegexOption.DOT_MATCHES_ALL,
)

private fun spanRe(name: String) = Regex(
    """<span class="link-card-$name">(.*?)</span>""",
    RegexOption.DOT_MATCHES_ALL,
)

private val HOST_RE = spanRe("host")
private val TITLE_RE = spanRe("title")
private val DESC_RE = spanRe("desc")
private val THUMB_SRC_RE = Regex("""<img\b[^>]*\bclass="link-card-thumb"[^>]*\bsrc="([^"]*)"""")

private fun attrOf(tag: String, name: String): String? =
    Regex("""\b$name="([^"]*)"""").find(tag)?.groupValues?.get(1)

private fun inner(re: Regex, html: String): String =
    unescapeEntities(re.find(html)?.groupValues?.get(1).orEmpty())

/**
 * Every link preview in [html], in document order.
 *
 * A card with no `href` is skipped rather than drawn dead: the renderer refuses
 * to emit a card whose target fails its safe-href check, so a card without one
 * is not a card this client should be showing.
 */
fun linkCards(html: String): List<LinkCard> =
    CARD_RE.findAll(html).mapNotNull { match ->
        val tag = match.value
        val href = attrOf(tag, "href")?.let(::unescapeEntities).orEmpty()
        if (href.isBlank()) return@mapNotNull null
        val classes = attrOf(tag, "class").orEmpty()
        val body = match.groupValues[1]
        LinkCard(
            url = href,
            host = inner(HOST_RE, body),
            title = inner(TITLE_RE, body),
            description = inner(DESC_RE, body),
            // Only our own proxied thumbnails. The server stores a copy and
            // serves it from /media, so an absolute URL here would mean its
            // guard failed — and honouring it would turn that into a request to
            // somebody else's host, which is the whole point of proxying.
            thumbnailUrl = THUMB_SRC_RE.find(body)?.groupValues?.get(1)
                ?.takeIf { it.startsWith("/media/") },
            hero = classes.contains("link-card--hero"),
            embeddable = classes.contains("link-card--embed"),
        )
    }.toList()

/** A body with its link cards removed — the text half of a message whose
 *  previews are drawn separately. */
fun stripLinkCards(html: String): String = html.replace(CARD_RE, "")

/**
 * A body with each link card reduced to its title.
 *
 * For the one-line previews — a room-list line, a promoted excerpt, a quoted
 * reply — which have no room to draw a card and must not simply lose the
 * message either: a message that is nothing but a shared link would strip to
 * blank and preview as though it were empty. The title is what a person would
 * say the message was.
 */
fun flattenLinkCards(html: String): String =
    CARD_RE.replace(html) { match ->
        val title = inner(TITLE_RE, match.groupValues[1])
        // Re-escaped: this goes back into a string that is still HTML and will
        // be parsed once more downstream. Unescaping it here and leaving it
        // would let a title containing "<" eat the rest of the body.
        if (title.isBlank()) "" else escapeEntities(title)
    }
