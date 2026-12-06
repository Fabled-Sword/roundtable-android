package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.api.ReactionsApi
import com.fabledsword.roundtable.models.wire.Author
import com.fabledsword.roundtable.models.wire.ReactionRequest
import com.fabledsword.roundtable.models.wire.ReactionResult
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/** Reaction target-type discriminators (server VALID_TARGETS).
 *
 *  "comment" is gone with the comment subsystem. The message target is what
 *  replaced it: a promoted card's reaction bar targets the anchor message, so
 *  reacting from the stream lands in the conversation rather than beside it.
 */
object ReactionTarget {
    const val POST = "post"
    const val MESSAGE = "message"
}

/** Toggles reactions on posts and messages (the same primitive backs both).
 *  Returns the target's authoritative reaction summary after the toggle. */
@Singleton
class ReactionsRepository @Inject constructor(
    retrofit: Retrofit,
    private val goldStars: GoldStarStore,
) {
    private val api: ReactionsApi = retrofit.create()

    /** A star toggle also moves your hand: the hand it returns goes to the
     *  store, and a refused one (none left, or the owner just turned stars
     *  off) re-reads it, so the slot shows why rather than doing nothing. */
    suspend fun toggle(
        targetType: String,
        targetId: String,
        emoji: String,
    ): ReactionResult {
        val result = runCatching {
            api.toggle(ReactionRequest(targetType = targetType, targetId = targetId, emoji = emoji))
        }
        if (isGoldStar(emoji)) {
            val done = result.getOrNull()
            if (done != null) goldStars.apply(done.goldStars) else goldStars.refresh()
        }
        return result.getOrThrow()
    }

    /** Who put [emoji] on this thing, oldest first — the first to react is the
     *  one everybody after them agreed with. */
    suspend fun reactors(
        targetType: String,
        targetId: String,
        emoji: String,
    ): List<Author> = api.reactors(targetType, targetId, emoji).users
}
