package com.fabledsword.roundtable.voice

import org.junit.jupiter.api.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.assertEquals

class AudioLevelTest {
    @Test
    fun `rms of a constant half-scale buffer is one half`() {
        val buffer = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(16384.toShort()).putShort(16384.toShort())
        buffer.flip()
        assertEquals(0.5f, rms16(buffer), 0.001f)
    }

    @Test
    fun `rms of silence is zero`() {
        val buffer = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putShort(0.toShort()).putShort(0.toShort())
        buffer.flip()
        assertEquals(0f, rms16(buffer), 0.001f)
    }
}
