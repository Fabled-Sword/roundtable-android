package com.fabledsword.roundtable.groups

/**
 * Moving one channel in a space's list.
 *
 * Its own function, and tested, because reordering reads as trivial until you
 * write it twice: removing the moved id before inserting it shifts every index
 * after it, so moving down past a neighbour and moving up past the same
 * neighbour are not the same splice. An order that is wrong by one renders a
 * perfectly ordinary-looking list.
 *
 * Ids rather than channels, because ids are what the server takes — the reorder
 * route rewrites a whole list at once (`{"room_ids": [...]}`) rather than
 * accepting one channel and an index. Two owners dragging at the same moment
 * with per-channel writes settle on an order neither of them chose; a
 * whole-list write is at least somebody's arrangement.
 */
fun moveBy(ids: List<String>, id: String, delta: Int): List<String> {
    val from = ids.indexOf(id)
    if (from < 0) return ids
    // Clamped, not wrapped. A channel that jumps from the top of the list to
    // the bottom because somebody tapped "Move up" once too often is a
    // surprise, not a shortcut. Clamping also absorbs delta == 0 and both
    // ends, so the "nothing to do" case is one comparison rather than three
    // guards — which detekt's two-return ceiling wanted anyway.
    val to = (from + delta).coerceIn(0, ids.lastIndex)
    return if (to == from) {
        ids
    } else {
        ids.toMutableList().apply {
            removeAt(from)
            // Inserted AFTER the removal, so `to` is already the index the
            // target has settled into — which is why this needs no
            // direction-dependent ±1.
            add(to, id)
        }
    }
}
