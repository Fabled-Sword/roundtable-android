package com.fabledsword.roundtable.util

// The one piece of body HTML that needs rewriting before it is flattened,
// rather than reading after. Its own file because FeedFormat.kt is at
// detekt's eleven-functions-per-file ceiling — and because this is a
// self-contained answer to a single question: how does a role look like a
// role once the markup is gone.

private val ROLE_CHIP_RE = Regex(
    """<span\b[^>]*\bclass="mention mention--role"[^>]*>(.*?)</span>""",
    RegexOption.DOT_MATCHES_ALL,
)
private val ROLE_COLOR_RE = Regex("""--role-color:\s*([^;"']+)""")

/**
 * Turn a `@role` chip into something the HTML flattener keeps.
 *
 * A person's mention survives as an `<a>`, so it arrives styled and tappable. A
 * role's is a `<span>` carrying a CSS custom property, and `HtmlCompat.fromHtml`
 * drops both — leaving `@Moderators` as ordinary text, indistinguishable from
 * somebody typing those characters. Applied BEFORE the flatten, for the same
 * reason [coverSpoilers] is: afterwards the information is gone.
 *
 * `<font>` and `<b>` are chosen because they are what the platform parser
 * understands; it turns them into the spans FeedFormat's span-applier already
 * knows. A role
 * whose colour can't be read still comes back bold, which is the part that
 * matters — a role mention should not look like prose.
 */
fun styleRoleMentions(html: String): String = ROLE_CHIP_RE.replace(html) { match ->
    val label = match.groupValues[1]
    val color = ROLE_COLOR_RE.find(match.value)?.groupValues?.get(1)?.trim()
    if (color.isNullOrBlank()) "<b>$label</b>" else """<font color="$color"><b>$label</b></font>"""
}
