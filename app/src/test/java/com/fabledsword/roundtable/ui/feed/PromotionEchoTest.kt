package com.fabledsword.roundtable.ui.feed

import com.fabledsword.roundtable.models.wire.Post
import com.fabledsword.roundtable.models.wire.PostGroup
import com.fabledsword.roundtable.models.wire.PromotionBlock
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PromotionEchoTest {

    private val first = "This message is promoted, to prove that people outside of this group won't see it"

    @Test
    fun `a pre-filled title is an echo of the first line, a written one is not`() {
        assertTrue(titleEchoes("This message is promoted, to prove that people outside of th...", first))
        assertTrue(titleEchoes("This message is promoted…", first))
        // The whole message as the title is the same echo.
        assertTrue(titleEchoes(first, first))
        assertFalse(titleEchoes("Proof that promotions stay in the group", first))
        assertFalse(titleEchoes("...", first))
    }

    @Test
    fun `a channel named for its group echoes the group, another channel does not`() {
        assertTrue(groupEchoes("The Homies", "the homies "))
        assertFalse(groupEchoes("Book Club", "general"))
    }

    @Test
    fun `the header pill drops only the group name the excerpt already says`() {
        val homies = PostGroup(id = "g", name = "The Homies")
        val fromItsOwnChannel = Post(id = "a", group = homies, promotion = PromotionBlock(roomLabel = "The Homies"))
        val fromAnotherChannel = Post(id = "b", group = homies, promotion = PromotionBlock(roomLabel = "plans"))
        assertEquals(null, headerLabel(fromItsOwnChannel))
        assertEquals("The Homies", headerLabel(fromAnotherChannel))
        assertEquals("Announcement", headerLabel(Post(id = "c", isAnnouncement = true)))
    }
}
