package com.fabledsword.roundtable.voice

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VadGateTest {
    @Test
    fun `opens when level clears the threshold`() {
        val gate = VadGate()
        assertTrue(gate.update(0.05f, 0L))
    }

    @Test
    fun `stays closed below the absolute floor`() {
        val gate = VadGate()
        assertFalse(gate.update(0.001f, 0L))
    }

    @Test
    fun `holds open through a brief dip then closes after the hangover`() {
        val gate = VadGate()
        assertTrue(gate.update(0.08f, 0L)) // clears threshold → open
        assertTrue(gate.update(0.001f, 100L)) // dip starts, hangover running
        assertTrue(gate.update(0.001f, 300L)) // 200ms since dip < 250ms hangover
        assertFalse(gate.update(0.001f, 400L)) // 300ms since dip ≥ hangover → closed
    }
}
