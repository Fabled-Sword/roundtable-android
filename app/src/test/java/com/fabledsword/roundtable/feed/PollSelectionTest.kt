package com.fabledsword.roundtable.feed

import com.fabledsword.roundtable.models.wire.PollOptionSummary
import com.fabledsword.roundtable.models.wire.PollSummary
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PollSelectionTest {
    private fun poll(
        multiple: Boolean,
        vararg voted: String,
    ) = PollSummary(
        id = "p",
        multipleChoice = multiple,
        options = listOf("a", "b", "c").map { PollOptionSummary(id = it, text = it, voted = it in voted) },
    )

    @Test
    fun `single choice replaces the selection`() {
        assertEquals(listOf("b"), nextPollSelection(poll(multiple = false, "a"), "b"))
    }

    @Test
    fun `single choice tapping the current choice clears it`() {
        assertEquals(emptyList(), nextPollSelection(poll(multiple = false, "a"), "a"))
    }

    @Test
    fun `multiple choice adds an unselected option`() {
        assertEquals(listOf("a", "c"), nextPollSelection(poll(multiple = true, "a"), "c"))
    }

    @Test
    fun `multiple choice removes a selected option`() {
        assertEquals(listOf("a"), nextPollSelection(poll(multiple = true, "a", "b"), "b"))
    }

    @Test
    fun `a plain option is labelled by its text`() {
        assertEquals("Pizza", pollOptionLabel(PollOptionSummary(id = "a", text = "Pizza")))
    }

    @Test
    fun `a candidate date is labelled by its date, not its note`() {
        val option = PollOptionSummary(
            id = "a",
            text = "after the game",
            startsAt = "2026-12-12T00:00:00Z",
            allDay = true,
        )
        val label = pollOptionLabel(option)
        assertTrue(label.contains("Dec 12"), label)
        assertFalse(label.contains("after the game"), label)
    }
}
