package com.fabledsword.roundtable.voice

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class ConnectionQualityTest {
    @Test
    fun `low loss and rtt is good`() {
        assertEquals(ConnectionQuality.Good, qualityFrom(lossPercent = 0.5f, rttMs = 80f))
    }

    @Test
    fun `fair loss downgrades to fair`() {
        assertEquals(ConnectionQuality.Fair, qualityFrom(lossPercent = 2f, rttMs = 40f))
    }

    @Test
    fun `high rtt is poor even with no loss`() {
        assertEquals(ConnectionQuality.Poor, qualityFrom(lossPercent = 0f, rttMs = 350f))
    }

    @Test
    fun `takes the worse of loss and rtt`() {
        assertEquals(ConnectionQuality.Poor, qualityFrom(lossPercent = 6f, rttMs = 40f))
    }
}
