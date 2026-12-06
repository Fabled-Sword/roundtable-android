package com.fabledsword.roundtable.groups

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The two directions are genuinely different code paths once the moved id is
 * removed before being inserted, so both are asserted rather than one being
 * assumed to imply the other.
 */
class ChannelOrderTest {

    private val list = listOf("a", "b", "c", "d")

    @Test
    fun `steps one place in each direction`() {
        assertEquals(listOf("a", "c", "b", "d"), moveBy(list, "c", -1))
        assertEquals(listOf("a", "c", "b", "d"), moveBy(list, "b", 1))
    }

    @Test
    fun `clamps at the ends rather than wrapping around`() {
        // Tapping "Move up" on the first row should do nothing at all — not
        // send it to the bottom, which is the surprise a wrap would deliver.
        assertEquals(list, moveBy(list, "a", -1))
        assertEquals(list, moveBy(list, "d", 1))
    }

    @Test
    fun `accepts a jump larger than the distance to the end`() {
        assertEquals(listOf("d", "a", "b", "c"), moveBy(list, "d", -10))
    }

    @Test
    fun `leaves the list alone when the id is not in it`() {
        assertEquals(list, moveBy(list, "z", 1))
    }

    @Test
    fun `does not mutate the list it was given`() {
        val original = list.toList()
        moveBy(list, "a", 3)
        assertEquals(original, list)
    }
}
