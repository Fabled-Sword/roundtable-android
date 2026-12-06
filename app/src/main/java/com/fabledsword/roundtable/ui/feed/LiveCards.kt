package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.chat.RealtimeClient
import com.fabledsword.roundtable.chat.ReactionUpdate
import com.fabledsword.roundtable.chat.applyReactionFrame
import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.models.wire.Post
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Cards keep up with reactions made by other people while they are on screen:
 * the post's own bar, and the anchor message a promoted card shows.
 *
 * Held as a property rather than added as a method: the three list surfaces that
 * share [FeedUiState] (the stream, a group's stream, the stream filtered to one
 * label) can each take it without spending one of detekt's eleven functions, and
 * they all want identical behaviour.
 *
 * Collecting [RealtimeClient.reactions] is also what holds the socket open (the
 * client is ref-counted on its subscribers), so a screen that wants live cards
 * pays for the connection it uses and nothing else does.
 */
class LiveCards(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<FeedUiState>,
    private val realtime: RealtimeClient,
    private val currentUserId: String? = null,
) {
    fun start() {
        // Reactions arrive on their own channel — a post belongs to no room, so
        // they cannot be RealtimeEvents.
        scope.launch {
            realtime.reactions.collect { update ->
                state.update { current ->
                    current.copy(posts = current.posts.map { it.withReactionUpdate(update, currentUserId) })
                }
            }
        }
    }
}

/**
 * Fold a reaction frame into this post, if it is about this post.
 *
 * Two places one card can carry reactions: the post itself, and the anchor
 * message a promotion is a window onto. Both are matched by id, so a card that
 * isn't the target comes back unchanged and the caller can map the whole list.
 */
internal fun Post.withReactionUpdate(update: ReactionUpdate, selfId: String?): Post {
    val anchor = promotion?.anchor
    val onThisPost = update.targetType == ReactionTarget.POST && update.targetId == id
    val onThisAnchor = update.targetType == ReactionTarget.MESSAGE && anchor?.id == update.targetId
    return when {
        onThisPost -> copy(reactions = applyReactionFrame(reactions, update, selfId))
        onThisAnchor && anchor != null -> copy(
            promotion = promotion?.copy(
                anchor = anchor.copy(reactions = applyReactionFrame(anchor.reactions, update, selfId)),
            ),
        )
        else -> this
    }
}
