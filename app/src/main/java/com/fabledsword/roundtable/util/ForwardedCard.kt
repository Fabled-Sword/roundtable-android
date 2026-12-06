package com.fabledsword.roundtable.util

/**
 * Pulling forwarded messages out of a rendered body.
 *
 * The same job [BodyAttachment] does for attached files, for the same reason:
 * this client flattens body_html to an AnnotatedString, and a forward flattened
 * to text is somebody's name and their words run together with the sender's own,
 * with nothing to say the quotation is a quotation. So it is parsed out here and
 * drawn as a card.
 *
 * Everything in the card was written by the SERVER (chat/forwards.py) from the
 * row it quotes — a client never gets to say who said what. This file only
 * reads it back.
 *
 * Named for the type rather than the subject because detekt's
 * MatchingDeclarationName requires it.
 */

/** A forwarded message as the server rendered it. [compact] is the server's
 *  sizing decision, not this client's: one forward in a message renders full,
 *  several render compact, and the class it wrote is how that arrives. */
data class ForwardedCard(
    val messageId: String,
    val roomId: String,
    val head: String,
    val excerpt: String,
    val compact: Boolean,
)

private val FORWARD_RE = Regex(
    """<a\b[^>]*\bclass="forward-card[^"]*"[^>]*>(.*?)</a>""",
    RegexOption.DOT_MATCHES_ALL,
)
private val HEAD_RE = Regex(
    """<span class="forward-card-head">(.*?)</span>""",
    RegexOption.DOT_MATCHES_ALL,
)
private val BODY_RE = Regex(
    """<span class="forward-card-body">(.*?)</span>""",
    RegexOption.DOT_MATCHES_ALL,
)

private fun attrOf(tag: String, name: String): String? =
    Regex("""\b$name="([^"]*)"""").find(tag)?.groupValues?.get(1)

/**
 * Every forwarded message in [html], in document order.
 *
 * A card with no `data-message-id` is skipped rather than drawn empty — the
 * server writes that attribute for every forward it resolves, so its absence
 * means this is not one.
 */
fun forwardedCards(html: String): List<ForwardedCard> =
    FORWARD_RE.findAll(html).mapNotNull { match ->
        val tag = match.value
        val messageId = attrOf(tag, "data-message-id").orEmpty()
        if (messageId.isBlank()) return@mapNotNull null
        // The room comes from the href, which the server builds from the two ids
        // rather than taking from the document — the same guard the attachment
        // route relies on, so this reads it back the same way.
        val roomId = attrOf(tag, "href")
            ?.substringAfter("/rooms/", "")
            ?.substringBefore("?")
            .orEmpty()
        if (roomId.isBlank()) return@mapNotNull null
        ForwardedCard(
            messageId = messageId,
            roomId = roomId,
            head = unescapeEntities(HEAD_RE.find(match.groupValues[1])?.groupValues?.get(1).orEmpty()),
            excerpt = unescapeEntities(BODY_RE.find(match.groupValues[1])?.groupValues?.get(1).orEmpty()),
            compact = attrOf(tag, "class").orEmpty().contains("forward-card--compact"),
        )
    }.toList()

/** A body with its forward cards removed — the text half of a message whose
 *  quotations are drawn separately.
 *
 *  Not applied to the room-list preview: there, a forward reading as its own
 *  words on one line is exactly what that line wants. */
fun stripForwards(html: String): String = html.replace(FORWARD_RE, "")
