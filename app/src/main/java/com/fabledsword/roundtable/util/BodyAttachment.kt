package com.fabledsword.roundtable.util

import kotlin.math.roundToLong

/**
 * Pulling attached files out of a rendered body.
 *
 * The companion to [inlineImageSrcs] in FeedFormat, and here for the same
 * reason: a chat message has no media array — the server materializes those
 * rows for posts only — so the anchor the renderer wrote IS the attachment.
 * Flatten the body to text and all that survives is a filename that looks like a
 * link and does nothing.
 *
 * A separate file rather than more of FeedFormat because that one is already
 * near detekt's per-file function ceiling, and these belong together anyway.
 * Named for the type rather than the subject because detekt's
 * MatchingDeclarationName requires it: one class-like declaration in a file
 * means the file wears its name.
 */

/** An attached file as the server rendered it: what to call it, where to get it,
 *  and how big it is. */
data class BodyAttachment(val filename: String, val href: String, val byteSize: Long)

private val ATTACHMENT_RE = Regex(
    """<a\b[^>]*\bclass="attachment"[^>]*>(.*?)</a>""",
    RegexOption.DOT_MATCHES_ALL,
)

private fun attr(tag: String, name: String): String? =
    Regex("""\b$name="([^"]*)"""").find(tag)?.groupValues?.get(1)

/**
 * Every attached file in [html], in document order.
 *
 * Only `/api/media/file/…` hrefs are emitted. That is the one address the server
 * is willing to write for a file — `posts/render.py::_render_file` builds it
 * from the asset id rather than taking it from the document, precisely so a body
 * cannot aim an "attachment" somewhere else — so anything else appearing here
 * would mean that guard failed, and honouring it would turn the failure into a
 * download from somebody else's host.
 */
fun inlineAttachments(html: String): List<BodyAttachment> =
    ATTACHMENT_RE.findAll(html).mapNotNull { match ->
        val tag = match.value
        val href = attr(tag, "href").orEmpty()
        if (!href.startsWith(FILE_ROUTE)) return@mapNotNull null
        // The anchor's text is the name; `download` carries the same string and
        // covers a body whose text was somehow emptied.
        val name = match.groupValues[1].ifBlank { attr(tag, "download").orEmpty() }
        BodyAttachment(
            filename = unescapeEntities(name).ifBlank { "File" },
            href = href,
            byteSize = attr(tag, "data-size")?.toLongOrNull() ?: 0L,
        )
    }.toList()

/** A body with its attachment anchors removed — the text half of a message whose
 *  files [inlineAttachments] renders as rows.
 *
 *  Not applied to the room-list preview, where a filename reading as plain text
 *  is exactly what that line wants. */
fun stripAttachments(html: String): String = html.replace(ATTACHMENT_RE, "")

/** A byte count as a person reads it. Mirrors the web client's `formatBytes` so
 *  the same file is described the same size in both places. */
fun formatBytes(bytes: Long): String {
    if (bytes < UNIT) return "$bytes B"
    var value = bytes.toDouble() / UNIT
    var unit = 0
    while (value >= UNIT && unit < BYTE_UNITS.lastIndex) {
        value /= UNIT
        unit++
    }
    // One decimal under ten, none above — "1.4 MB" is worth the digit, "237.4 MB"
    // is not. Rounded rather than truncated, matching the web client: the two
    // describe the same file and should not disagree about its size.
    val shown = if (value < ROUND_BELOW) {
        ((value * TENTHS).roundToLong() / TENTHS).toString()
    } else {
        value.roundToLong().toString()
    }
    return "$shown ${BYTE_UNITS[unit]}"
}

private const val FILE_ROUTE = "/api/media/file/"
private const val UNIT = 1024
private const val ROUND_BELOW = 10
private const val TENTHS = 10.0
private val BYTE_UNITS = listOf("KB", "MB", "GB")
