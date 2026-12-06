package com.fabledsword.roundtable.chat

/**
 * How much a conversation may interrupt you.
 *
 * The three settings and their words live here rather than in each surface that
 * offers them — the room list's menu draws this list, and a second copy would
 * be a second vocabulary for one setting. Server side:
 * notifications/levels.py; web side: utils/notifyLevel.ts.
 */
object NotifyLevel {
    const val ALL = "all"
    const val MENTIONS = "mentions"
    const val NONE = "none"

    /** In menu order, with the label a member reads. */
    val CHOICES = listOf(
        ALL to "Every message",
        MENTIONS to "Only when I'm named",
        NONE to "Nothing",
    )
}

/**
 * Silenced — the old `muted`, and the only level that changes how a room LOOKS.
 *
 * `all` and `mentions` differ in what reaches you, not in what the list shows:
 * a room you asked to hear everything from is not a room that should also
 * shout from the sidebar.
 */
fun isSilenced(level: String): Boolean = level == NotifyLevel.NONE
