package com.fabledsword.roundtable.store

import com.fabledsword.roundtable.models.wire.ChatMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * When to try again, and how a queued message settles into the transcript.
 *
 * Both are things nobody sees going wrong until a message is missing or
 * duplicated, which is the outcome this milestone exists to prevent.
 */
class OutboxTest {

    private fun http(code: Int) =
        HttpException(Response.error<Any>(code, "".toResponseBody("text/plain".toMediaType())))

    // A timeout is not a failure. The request may well have been committed —
    // that ambiguity is the whole reason a message carries its own id, and the
    // only safe reading is "try again and let the key settle it".
    @Test
    fun `transport trouble is always worth retrying`() {
        assertFalse(isPermanent(IOException("unreachable")))
        assertFalse(isPermanent(java.net.SocketTimeoutException()))
        assertFalse(isPermanent(RuntimeException("nothing to do with HTTP")))
    }

    @Test
    fun `a server-side error is worth retrying`() {
        for (code in listOf(500, 502, 503, 504)) assertFalse(isPermanent(http(code)), "$code")
    }

    // A considered "no" — not a member any more, a body it won't take. Retrying
    // forever is a queue that never drains while its owner watches.
    @Test
    fun `a refusal is final`() {
        for (code in listOf(400, 403, 404, 409, 413)) assertTrue(isPermanent(http(code)), "$code")
    }

    // The two 4xx codes that mean "later" rather than "no".
    @Test
    fun `timeouts and rate limits are not refusals`() {
        assertFalse(isPermanent(http(408)))
        assertFalse(isPermanent(http(429)))
    }
}

/** Reconciliation — the rule deciding whether a message appears once or twice,
 *  and where it ends up. */
class ReconcileTest {

    private fun msg(id: String, clientId: String? = null, at: String = "2026-08-07T09:00:00Z") =
        ChatMessage(id = id, clientId = clientId, roomId = "r1", createdAt = at)

    // The confirmation can arrive by two routes — the send response and the
    // realtime socket — and whichever lands first must leave one message.
    @Test
    fun `the local copy is replaced, not joined`() {
        val out = reconcile(listOf(msg("c1", "c1")), msg("s1", "c1", "2026-08-07T11:00:00Z"))
        assertEquals(1, out.size)
        assertEquals("s1", out.first().id)
    }

    @Test
    fun `applying it twice changes nothing`() {
        val server = msg("s1", "c1")
        val once = reconcile(listOf(msg("c1", "c1")), server)
        assertEquals(once, reconcile(once, server))
    }

    // The operator's requirement: a message queued at 09:00 and sent at 11:00
    // belongs where 11:00 puts it, after everything that happened in between —
    // not back at the position it was typed.
    @Test
    fun `a queued message takes the newest position when it lands`() {
        val before = listOf(msg("c1", "c1"), msg("s0", at = "2026-08-07T10:00:00Z"))
        val out = reconcile(before, msg("s1", "c1", "2026-08-07T11:00:00Z"))
        assertEquals(listOf("s1", "s0"), out.map { it.id })
    }

    @Test
    fun `someone else's message is simply added`() {
        assertEquals(listOf("s1", "s0"), reconcile(listOf(msg("s0")), msg("s1")).map { it.id })
    }

    // A message already in the list is updated where it stands rather than
    // moved, so an edit or a reaction doesn't make the transcript jump.
    @Test
    fun `a message already present is updated in place`() {
        val list = listOf(msg("s2"), msg("s1"), msg("s0"))
        val out = reconcile(list, msg("s1").copy(bodyHtml = "changed"))
        assertEquals(listOf("s2", "s1", "s0"), out.map { it.id })
        assertEquals("changed", out[1].bodyHtml)
    }
}
