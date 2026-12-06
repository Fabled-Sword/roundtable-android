package com.fabledsword.roundtable.util

/**
 * The five entities the server's renderer writes, and their way back.
 *
 * `posts/render.py::_esc` is `html.escape(..., quote=True)`, which is exactly
 * these five and nothing else — so this is the whole set, not a common subset.
 * Anything the renderer puts inside a tag arrives escaped, and a reader pulling
 * text back out of body_html has to undo it before a person sees it.
 *
 * Hoisted here when a third reader needed it ([LinkCard], after [BodyAttachment]
 * and [ForwardedCard]). Two identical private copies is a coincidence; three is
 * drift, and the failure mode is quiet — one copy learning about an entity the
 * others don't, so the same title reads correctly in one place and shows raw
 * `&amp;` in another.
 */

/**
 * Turn escaped markup back into the text it stands for.
 *
 * `&amp;` LAST, deliberately: doing it first would turn `&amp;lt;` — which is a
 * literal "&lt;" somebody typed — into `&lt;` and then into "<", decoding twice
 * and inventing a tag the author never wrote.
 */
fun unescapeEntities(text: String): String = text
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#x27;", "'")
    .replace("&amp;", "&")

/**
 * The inverse, for text being put BACK into a string that is still HTML and
 * will be parsed again downstream.
 *
 * `&` first, for the mirror of the reason above: escaping it after the others
 * would re-escape the ampersands they just introduced.
 */
fun escapeEntities(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
    .replace("'", "&#x27;")
