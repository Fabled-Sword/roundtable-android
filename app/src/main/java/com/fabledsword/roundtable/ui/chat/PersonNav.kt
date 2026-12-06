package com.fabledsword.roundtable.ui.chat

/**
 * Where the person sheet can send you.
 *
 * A holder rather than two more parameters on ChatRoomScreen, which already
 * carries five nav lambdas — the same reason [MessageActions] exists one file
 * over. Its own file because detekt asks a file with a single class-like
 * declaration to be named after it, and PersonSheet.kt is about the sheet.
 */
class PersonNav(
    val onOpenProfile: (handle: String) -> Unit,
    val onOpenRoom: (roomId: String, title: String) -> Unit,
)
