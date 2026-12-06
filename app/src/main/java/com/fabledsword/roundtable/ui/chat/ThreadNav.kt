package com.fabledsword.roundtable.ui.chat

import androidx.compose.runtime.Immutable

/**
 * How a message gets to its place in the timeline — a gathered reply, or the
 * quote above one.
 *
 * There is no set of loaded ids to check against: [onJump] fetches what
 * it needs (see MessageJumpState and the server's `until`), so every row is
 * tappable and the ones too far back say so instead of being silently inert.
 *
 * Its own file because detekt asks a file with a single top-level class to be
 * named after it, and this is genuinely a shared type rather than a helper
 * belonging to either the timeline or the lenses over it.
 */
@Immutable
internal class ThreadNav(
    val onJump: (String) -> Unit,
)
