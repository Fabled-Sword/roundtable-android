package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerUrlTest {
    @Test
    fun `assumes https for a bare host`() {
        assertEquals("https://your.community", normalizeServerUrl("your.community"))
    }

    @Test
    fun `keeps an https url and trims a trailing slash`() {
        assertEquals("https://your.community", normalizeServerUrl("https://your.community/"))
    }

    @Test
    fun `rejects a plain http url`() {
        assertNull(normalizeServerUrl("http://your.community"))
    }

    @Test
    fun `rejects http regardless of case`() {
        assertNull(normalizeServerUrl("HTTP://your.community"))
    }

    @Test
    fun `rejects blank input`() {
        assertNull(normalizeServerUrl("   "))
    }
}
