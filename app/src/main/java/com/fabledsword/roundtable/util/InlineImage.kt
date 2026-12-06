package com.fabledsword.roundtable.util

/**
 * The pictures inside a rendered body, and the two sizes each one has.
 *
 * A body has no separate media array, so the inline `<img>` IS the image, and
 * rendering the body as text alone silently drops it. Paired with
 * [stripInlineText]: pull the pictures out, render the rest as text.
 *
 * Named for the type rather than the subject because detekt's
 * MatchingDeclarationName requires it.
 */

/**
 * One picture, at the size the transcript draws and the size the viewer opens.
 *
 * They are usually different files. The transcript caps how tall a picture may
 * render, so fetching full resolution to draw it small was paying for pixels
 * nobody saw — every image, every scroll, on whatever connection somebody was
 * on. The server now writes the smaller rendition as
 * `src` and the full one as `data-full`.
 *
 * [full] falls back to [src] when the server sent no second size: a body from
 * before this existed, or a source too small to have more than one rendition.
 * In both cases `src` IS the full picture, so the fallback is the truth rather
 * than a degradation.
 *
 * [animated] is the file that MOVES, and null for the overwhelming majority of
 * pictures, which do not. It is a third file rather than a flag on [src]: the
 * transcript draws the still until somebody asks for motion, so both have to be
 * addressable at once. The server emits it only once a transcode has landed —
 * before that the body carries `data-transcode` instead, saying why there is
 * nothing to play, which this reader deliberately does not parse: the phone has
 * nothing to offer about a transcode it cannot retry.
 */
data class InlineImage(val src: String, val full: String, val animated: String? = null)

private val IMG_TAG_RE = Regex("""<img\b[^>]*>""")
private val SRC_RE = Regex("""\bsrc="([^"]*)"""")
private val FULL_RE = Regex("""\bdata-full="([^"]*)"""")
// Read off the <img>, not the wrapping <span class="rt-anim"> — the span
// carries data-animated="1" as a marker for CSS, the img carries the URL. The
// /media/ guard below rejects the marker anyway, which is the belt to that brace.
private val ANIMATED_RE = Regex("""\bdata-animated="([^"]*)"""")

/**
 * Every inline picture in [html], in document order.
 *
 * Only `/media/…` sources are emitted, matching what the server is willing to
 * write (`posts/render.py::_render_image` refuses anything else, for `src` and
 * `data-full` alike). An absolute URL in a body would mean the server's guard
 * failed, and honouring it here would turn that into a request to somebody
 * else's host.
 */
fun inlineImages(html: String, revealSpoilers: Boolean = false): List<InlineImage> =
    IMG_TAG_RE.findAll(html)
        // A covered picture is simply not fetched until it is asked for.
        // Loading it and blurring it would be one Modifier away from showing
        // it, and `Modifier.blur` is a no-op below API 31 — a silent leak on
        // exactly the devices least likely to be tested on.
        .filter { revealSpoilers || !it.value.contains("""class="spoiler"""") }
        // A link preview's thumbnail is ALSO served from /media (the server
        // proxies it rather than hotlinking), so without this it was scooped up
        // here and drawn as though the message had a photo attached — floating
        // below the card's text with nothing to connect them. It belongs to the
        // card, and LinkCardRow draws it there.
        .filter { !it.value.contains("""class="link-card-thumb"""") }
        .mapNotNull { match ->
            val tag = match.value
            val src = SRC_RE.find(tag)?.groupValues?.get(1)?.takeIf { it.startsWith("/media/") }
                ?: return@mapNotNull null
            val full = FULL_RE.find(tag)?.groupValues?.get(1)?.takeIf { it.startsWith("/media/") }
            val animated = ANIMATED_RE.find(tag)?.groupValues?.get(1)?.takeIf { it.startsWith("/media/") }
            InlineImage(src = src, full = full ?: src, animated = animated)
        }
        .toList()

/** Just the drawing sizes, for the surfaces that only need to know whether a
 *  body has a picture in it at all. */
fun inlineImageSrcs(html: String, revealSpoilers: Boolean = false): List<String> =
    inlineImages(html, revealSpoilers).map { it.src }
