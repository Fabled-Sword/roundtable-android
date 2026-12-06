package com.fabledsword.roundtable.auth

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SsoRedirectTest {
    @Test
    fun `parses a success code`() {
        val result = SsoRedirect.parse("roundtable://auth?code=abc.def-ghi_jkl")
        assertEquals(SsoRedirectResult.Code("abc.def-ghi_jkl"), result)
    }

    @Test
    fun `parses an error slug`() {
        val result = SsoRedirect.parse("roundtable://auth?error=invite_required")
        assertEquals(SsoRedirectResult.Error("invite_required"), result)
    }

    @Test
    fun `prefers code over error when both are present`() {
        val result = SsoRedirect.parse("roundtable://auth?code=xyz&error=whatever")
        assertEquals(SsoRedirectResult.Code("xyz"), result)
    }

    @Test
    fun `parses a link code`() {
        val result = SsoRedirect.parse("roundtable://auth?link_code=lc.123-456_789")
        assertEquals(SsoRedirectResult.LinkCode("lc.123-456_789"), result)
    }

    @Test
    fun `parses a link error slug`() {
        val result = SsoRedirect.parse("roundtable://auth?link_error=already_linked_elsewhere")
        assertEquals(SsoRedirectResult.LinkError("already_linked_elsewhere"), result)
    }

    @Test
    fun `ignores an unrelated scheme`() {
        assertNull(SsoRedirect.parse("https://example.com/auth?code=abc"))
    }

    @Test
    fun `returns null when neither code nor error is present`() {
        assertNull(SsoRedirect.parse("roundtable://auth"))
    }
}
