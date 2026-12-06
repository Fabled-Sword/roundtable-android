package com.fabledsword.roundtable.voice

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class PendingIceTest {
    @Test
    fun `queues while closed, flushes in order, then applies immediately once open`() {
        val applied = mutableListOf<String>()
        val pending = PendingIce<String>()

        pending.submit("a") { applied.add(it) }
        pending.submit("b") { applied.add(it) }
        assertEquals(emptyList<String>(), applied) // gate closed → queued, nothing applied

        pending.flush { applied.add(it) }
        assertEquals(listOf("a", "b"), applied) // flushed in arrival order

        pending.submit("c") { applied.add(it) }
        assertEquals(listOf("a", "b", "c"), applied) // gate open → applied immediately
    }
}
