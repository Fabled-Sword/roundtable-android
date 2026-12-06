package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.models.wire.Post

/*
 * What a promoted card can leave out because the transcript under it already
 * says it.
 *
 * A promotion's title is pre-filled from its first message, cut short with an
 * ellipsis. Left as it came, the card printed that message twice: once as a
 * clipped headline, then in full as the first line of the excerpt. The group
 * did the same — a pill in the header, then a chip naming the channel, which in
 * a space with one channel is the same name.
 * Both are dropped only when they are an echo; a title the
 * promoter wrote, or a channel called something other than its space, is
 * information and stays.
 */

private val ELLIPSIS = Regex("""(\.\.\.|…)\s*$""")
private val SPACE = Regex("""\s+""")

private fun normalized(text: String) = text.replace(SPACE, " ").trim()

/** True when [title] is just the start of [firstLine] (the excerpt's first
 *  message, as plain text) — the pre-filled title nobody changed. */
fun titleEchoes(title: String, firstLine: String): Boolean {
    val stem = normalized(title.replace(ELLIPSIS, ""))
    return stem.isNotEmpty() && normalized(firstLine).startsWith(stem, ignoreCase = true)
}

/** True when the excerpt's channel chip already names the group. */
fun groupEchoes(groupName: String, roomLabel: String): Boolean =
    normalized(groupName).equals(normalized(roomLabel), ignoreCase = true)

/** The pill in a card's header: "Announcement", else the group's name — unless
 *  the excerpt's channel chip already says that same name. */
fun headerLabel(post: Post): String? = when {
    post.isAnnouncement -> "Announcement"
    post.group == null -> null
    post.promotion != null && groupEchoes(post.group.name, post.promotion.roomLabel) -> null
    else -> post.group.name
}
