package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.Post
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-scoped bus for feed mutations made outside the feed screen. The feed and
 * group-feed view models collect these so their lists stay in sync without a
 * full refresh. One-slot SharedFlow with a small extra buffer to absorb bursts.
 *
 * Promoting a conversation out of a channel publishes [postCreated], so the new
 * card is at the top of the stream when the member goes back to it.
 */
@Singleton
class FeedEventBus @Inject constructor() {
    private val flow = MutableSharedFlow<FeedEvent>(extraBufferCapacity = BUFFER)
    val events: SharedFlow<FeedEvent> = flow.asSharedFlow()

    fun postCreated(post: Post) {
        flow.tryEmit(FeedEvent.Created(post))
    }

    private companion object {
        const val BUFFER = 8
    }
}
