package com.fabledsword.roundtable.update

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the server's build is offered: a higher code AND a different name. */
class IsUpgradeTest {

    @Test
    fun `a newer build of changed code is offered`() {
        assertTrue(isUpgrade(200, "2026.12.05.1500", localCode = 100, localName = "2026.12.04.0900"))
    }

    @Test
    fun `a rebuild of the same app is not news`() {
        assertFalse(isUpgrade(200, "2026.12.04.0900", localCode = 100, localName = "2026.12.04.0900"))
    }

    @Test
    fun `an older or equal code is never offered, whatever its name`() {
        assertFalse(isUpgrade(100, "2026.12.05.1500", localCode = 100, localName = "2026.12.04.0900"))
    }
}
