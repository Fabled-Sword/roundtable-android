package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What this place does with a member's things — and what it does not.
 *
 * The copy is NOT written here. It is served by `content/welcome.py` and these
 * types only carry it, which is the point: this app and the web app would
 * otherwise hold two independently-worded sets of claims about what the server
 * does, free to drift apart. A drifted privacy claim is the exact failure the
 * disclosure exists to prevent, so there is one text and both clients render it.
 *
 * Everything here is plain text and must be drawn as plain text. That is what
 * lets the operator's [Welcome.intro] — an admin-supplied string — travel the
 * same path without becoming a way to assert something the code does not do.
 */
@Serializable
data class DisclosureItem(
    val title: String = "",
    val body: String = "",
)

/**
 * A section of the page.
 *
 * [tone] is what the section IS, not how it looks — the server does not ship
 * styling, because deciding this app's layout from Python is the coupling the
 * move was meant to avoid. `caveat` is the one that carries weight: it marks the
 * half of the page that takes something back, and it must not be drawn as
 * quietly as the rest.
 *
 * [paragraphs] and [items] are both always present and either may be empty, so
 * one renderer serves every section and a section added server-side needs no
 * change here. Defaults are supplied for the same reason — a client that
 * crashed on an unfamiliar payload would make the copy unshippable.
 */
@Serializable
data class DisclosureSection(
    val key: String = "",
    val heading: String = "",
    val tone: String = TONE_NEUTRAL,
    val paragraphs: List<String> = emptyList(),
    val items: List<DisclosureItem> = emptyList(),
) {
    companion object {
        const val TONE_NEUTRAL = "neutral"
        const val TONE_THESIS = "thesis"
        const val TONE_CAVEAT = "caveat"
    }
}

@Serializable
data class Disclosure(
    val title: String = "",
    val lede: String = "",
    /** Shown on the permanent page, where there is nothing to dismiss. */
    val footer: String = "",
    val sections: List<DisclosureSection> = emptyList(),
)

/**
 * The disclosure plus this member's ack state.
 *
 * [needsAck] is the SERVER's answer, never one this app works out from a stored
 * version: a first-run screen a client can decide it has already shown is a
 * first-run screen that can silently never appear.
 */
@Serializable
data class Welcome(
    val version: Int = 0,
    @SerialName("needs_ack") val needsAck: Boolean = false,
    /** The operator's own paragraph, and the only part they write. May be null. */
    val intro: String? = null,
    val disclosure: Disclosure = Disclosure(),
)

/** Response to acknowledging the current disclosure version. */
@Serializable
data class WelcomeAck(
    val version: Int = 0,
    @SerialName("needs_ack") val needsAck: Boolean = false,
)
