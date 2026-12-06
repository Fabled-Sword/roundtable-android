package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PkceTest {
    @Test
    fun `challenge matches the RFC 7636 S256 test vector`() {
        // RFC 7636 Appendix B — the canonical verifier→challenge pair. The server's
        // _pkce_challenge computes exactly this, so a match proves byte-for-byte parity.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", Pkce.challenge(verifier))
    }

    @Test
    fun `verifier is url-safe base64 without padding`() {
        val verifier = Pkce.newVerifier()
        assertEquals(EXPECTED_VERIFIER_LENGTH, verifier.length)
        assertTrue(verifier.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }

    private companion object {
        // 32 random bytes → base64url without padding = 43 chars.
        const val EXPECTED_VERIFIER_LENGTH = 43
    }
}
