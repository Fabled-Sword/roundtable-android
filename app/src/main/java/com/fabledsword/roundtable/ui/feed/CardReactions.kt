package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.feed.ReactionsRepository
import com.fabledsword.roundtable.feed.toggleReactionLocally
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.ReactionSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What a card's reaction bar acts on.
 *
 * A promoted card is a LENS on a conversation rather than a copy of one, so its
 * reactions land on the ANCHOR MESSAGE: reacting from the stream is the same
 * act as reacting in the channel, one object, no divergence. The web client has
 * always worked this way. The app reacted to the POST instead, so the same 👍
 * pressed on a phone and in a browser landed on two different rows and neither
 * could see the other — and the stream's own ranking weighs anchor reactions
 * (anchor_weight_reaction), so half of them weren't being counted at all.
 *
 * A post with no anchor keeps its own bar. Nothing creates one today — every
 * post is a promotion — but the fallback is what makes these safe to call
 * without asking which kind of card this is.
 */
internal val Post.reactionTargetType: String
    get() = if (promotion?.anchor != null) ReactionTarget.MESSAGE else ReactionTarget.POST

internal val Post.reactionTargetId: String
    get() = promotion?.anchor?.id ?: id

/** The summary this card shows — the same object [reactionTargetId] names, so
 *  the bar can't display one thing and toggle another. */
internal val Post.cardReactions: List<ReactionSummary>
    get() = promotion?.anchor?.reactions ?: reactions

/** Put a summary back wherever [cardReactions] read it from. */
internal fun Post.withCardReactions(summary: List<ReactionSummary>): Post {
    val anchor = promotion?.anchor
    return if (anchor == null) {
        copy(reactions = summary)
    } else {
        copy(promotion = promotion?.copy(anchor = anchor.copy(reactions = summary)))
    }
}

/**
 * Toggle a reaction on a card in this feed: optimistic, then reconciled with
 * the server's authoritative summary, reverting the list if the call fails.
 *
 * One definition for the three surfaces that share [FeedUiState] — the stream,
 * a group's stream, a filtered stream. They had a copy each, and a copy each is
 * how the app came to disagree with the web client about what a card's
 * reactions even belong to.
 */
internal fun MutableStateFlow<FeedUiState>.toggleCardReaction(
    scope: CoroutineScope,
    reactions: ReactionsRepository,
    postId: String,
    emoji: String,
) {
    val snapshot = value.posts
    val post = snapshot.firstOrNull { it.id == postId } ?: return
    updatePost(postId) { it.withCardReactions(toggleReactionLocally(it.cardReactions, emoji)) }
    scope.launch {
        runCatching { reactions.toggle(post.reactionTargetType, post.reactionTargetId, emoji) }
            .onSuccess { result -> updatePost(postId) { it.withCardReactions(result.reactions) } }
            .onFailure { update { s -> s.copy(posts = snapshot) } }
    }
}
