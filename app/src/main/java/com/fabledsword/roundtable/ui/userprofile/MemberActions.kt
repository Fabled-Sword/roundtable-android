package com.fabledsword.roundtable.ui.userprofile

/**
 * Everything the member profile can do, and everywhere it can send you.
 *
 * A holder rather than five more parameters on `MemberContent`, which had grown
 * to nine and carried `@Suppress("LongParameterList")` to say so. The suppress
 * is gone with this: a signature that needs silencing is a signature telling you
 * something. Same answer [com.fabledsword.roundtable.ui.chat.PersonNav] and
 * `MessageActions` already gave to the same pressure one package over.
 */
class MemberActions(
    val onSetBlocked: (Boolean) -> Unit,
    val onTogglePin: (String) -> Unit,
    val onPickPhoto: () -> Unit,
    val onOpenPhoto: (Int) -> Unit,
    /** Opens a conversation — the DM this profile starts, and any channel the
     *  two of you share. The title rides along because the room list is not
     *  loaded yet on the screen being navigated to. */
    val onOpenRoom: (roomId: String, title: String) -> Unit,
    /** Open a kept conversation. Rows in the lifted section go somewhere, for
     *  the same reason shared ground's do. */
    val onOpenPost: (postId: String) -> Unit,
)
