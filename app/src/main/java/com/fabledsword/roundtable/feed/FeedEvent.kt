package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.Post

/** A feed mutation raised from outside the feed screen (a promotion). The feed
 *  applies it to its in-memory list without a full refresh. */
sealed interface FeedEvent {
    data class Created(val post: Post) : FeedEvent
}
