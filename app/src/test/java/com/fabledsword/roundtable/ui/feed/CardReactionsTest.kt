package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.chat.ReactionCount
import com.fabledsword.roundtable.chat.ReactionUpdate
import com.fabledsword.roundtable.feed.ReactionTarget
import com.fabledsword.roundtable.models.wire.ChatMessage
import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.PromotionBlock
import com.fabledsword.roundtable.models.wire.ReactionSummary
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * What a card's reactions belong to.
 *
 * Both clients react to the ANCHOR, not the post; reacting to different rows
 * would land the same 👍 pressed in two places on two rows that cannot see each
 * other. These tests pin the target, and pin that the bar reads
 * from the same place it writes to — a card that shows one summary and toggles
 * another is the same bug wearing a different hat.
 */
class CardReactionsTest {

    private val anchor = ChatMessage(
        id = "m1",
        roomId = "room-1",
        bodyHtml = "<p>said</p>",
        reactions = listOf(ReactionSummary(emoji = "🔥", count = 2, you = false)),
    )

    private fun promoted() = Post(
        id = "post-1",
        reactions = listOf(ReactionSummary(emoji = "👍", count = 9, you = true)),
        promotion = PromotionBlock(roomId = "room-1", messageCount = 1, anchor = anchor),
    )

    private fun bare() = Post(
        id = "post-2",
        reactions = listOf(ReactionSummary(emoji = "👍", count = 1, you = true)),
    )

    @Test
    fun `a promoted card reacts to its anchor, not to the post`() {
        val post = promoted()
        assertEquals(ReactionTarget.MESSAGE, post.reactionTargetType)
        assertEquals("m1", post.reactionTargetId)
        assertEquals(anchor.reactions, post.cardReactions)
    }

    @Test
    fun `a post with no anchor keeps its own bar`() {
        val post = bare()
        assertEquals(ReactionTarget.POST, post.reactionTargetType)
        assertEquals("post-2", post.reactionTargetId)
        assertEquals(post.reactions, post.cardReactions)
    }

    @Test
    fun `writing a summary back puts it where the bar read it from`() {
        val summary = listOf(ReactionSummary(emoji = "🎉", count = 1, you = true))

        val promoted = promoted().withCardReactions(summary)
        assertEquals(summary, promoted.promotion?.anchor?.reactions)
        // The post's own row is left alone — it is a different object.
        assertEquals(listOf(ReactionSummary(emoji = "👍", count = 9, you = true)), promoted.reactions)

        assertEquals(summary, bare().withCardReactions(summary).reactions)
    }

    @Test
    fun `a live frame for the anchor repaints the card`() {
        val update = ReactionUpdate(
            targetType = ReactionTarget.MESSAGE,
            targetId = "m1",
            emoji = "🔥",
            userId = "u-me",
            reacted = true,
            counts = listOf(ReactionCount("🔥", 3)),
        )
        val merged = promoted().withReactionUpdate(update, selfId = "u-me")
        assertEquals(
            listOf(ReactionSummary(emoji = "🔥", count = 3, you = true)),
            merged.promotion?.anchor?.reactions,
        )
    }

    @Test
    fun `a frame for somebody else's card is not this one`() {
        val update = ReactionUpdate(
            targetType = ReactionTarget.MESSAGE,
            targetId = "m-other",
            emoji = "🔥",
            userId = "u-me",
            reacted = true,
            counts = listOf(ReactionCount("🔥", 1)),
        )
        val original = promoted()
        assertSame(original, original.withReactionUpdate(update, selfId = "u-me"))
    }
}
