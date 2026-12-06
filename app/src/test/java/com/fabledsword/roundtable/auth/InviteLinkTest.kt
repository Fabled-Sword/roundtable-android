package com.fabledsword.roundtable.auth

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InviteLinkTest {
    @Test
    fun `parses server and token`() {
        val link = parseInviteLink("roundtable://invite?server=https%3A%2F%2Fmy.instance&token=abc-123")
        assertEquals(InviteLink(server = "https://my.instance", token = "abc-123"), link)
    }

    @Test
    fun `requires both server and token`() {
        assertNull(parseInviteLink("roundtable://invite?server=https://my.instance"))
        assertNull(parseInviteLink("roundtable://invite?token=abc-123"))
    }

    @Test
    fun `assumes https for a scheme-less server`() {
        val link = parseInviteLink("roundtable://invite?server=my.instance&token=abc-123")
        assertEquals(InviteLink(server = "https://my.instance", token = "abc-123"), link)
    }

    @Test
    fun `rejects an http server`() {
        assertNull(parseInviteLink("roundtable://invite?server=http%3A%2F%2Fmy.instance&token=abc-123"))
    }

    @Test
    fun `ignores the auth host`() {
        assertNull(parseInviteLink("roundtable://auth?server=https://my.instance&token=abc-123"))
    }

    @Test
    fun `ignores an unrelated scheme`() {
        assertNull(parseInviteLink("https://example.com/invite?server=x&token=y"))
    }
}
