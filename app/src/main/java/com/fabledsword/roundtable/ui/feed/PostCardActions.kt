package com.fabledsword.roundtable.ui.feed

/** The interactive actions a [PostCard] exposes, bundled to keep its parameter
 *  list small. onReport/onDelete drive the overflow menu (gated by ownership). */
data class PostCardActions(
    val onToggleReaction: (String) -> Unit,
    val onReport: () -> Unit = {},
    // Retitle your own promotion. The title is the only part you wrote, so it's
    // the only part you can take back — the transcript is fixed in the room.
    val onRename: () -> Unit = {},
    val onDelete: () -> Unit = {},
    // Put a removed post back. Only ever shown where the server would allow it
    // (see canRestorePost), so it isn't a button that 403s.
    val onRestore: () -> Unit = {},
    val onOpenTag: (String) -> Unit = {},
    val onOpenUser: (String) -> Unit = {},
    // Open the room behind a promotion. Only offered when the viewer is in it.
    val onOpenRoom: (roomId: String, title: String) -> Unit = { _, _ -> },
    // Filter the stream to that room — the ORIGIN axis. The commoner intent of
    // the two: reading more from a channel is a smaller step than entering it,
    // and unlike opening, it works for a room you aren't a member of.
    val onFilterRoom: (roomId: String, label: String) -> Unit = { _, _ -> },
    // Open the calendar event a poll in the transcript became. Null where the
    // screen can't navigate there, which hides the link rather than leaving a
    // dead one.
    val onOpenEvent: ((eventId: String) -> Unit)? = null,
)
