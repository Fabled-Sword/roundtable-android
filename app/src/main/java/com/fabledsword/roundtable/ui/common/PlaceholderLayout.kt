package com.fabledsword.roundtable.ui.common

/** What the content that is on its way looks like, so its placeholder can
 *  take the same shape. */
enum class PlaceholderLayout {
    /** A list of people, rooms, notifications or results: a face and two lines each. */
    ROWS,

    /** A stream of posts: cards with a header and a few lines of body. */
    CARDS,

    /** One thing in full (a post, a group, an event, a profile): a title and a page. */
    DETAIL,
}
