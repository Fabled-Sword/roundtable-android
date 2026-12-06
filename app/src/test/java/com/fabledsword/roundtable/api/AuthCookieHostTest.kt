package com.fabledsword.roundtable.api

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Which hosts get the session cookie attached.
 *
 * This one predicate is the whole of the security decision `AuthCookieInterceptor`
 * makes, and it decides it in both directions: too narrow and the app's own
 * pictures stop loading, too wide and somebody's session cookie is handed to a
 * third party because an image happened to be hosted there.
 *
 * It is wider than the Retrofit placeholder on purpose. The pictures under
 * `/media/` sit behind the session like everything else, and Coil composes its
 * URLs against the REAL host (it keys its
 * cache on the URL string, so a placeholder there would let one cache entry
 * serve two different servers to somebody who switches instances). The widening
 * is what keeps images loading; these tests are what keep it from widening
 * further than that.
 */
class AuthCookieHostTest {

    private val base = "https://roundtable.example.com"

    @Test
    fun `retrofit's placeholder is ours`() {
        assertTrue(isOurHost(BaseUrlInterceptor.PLACEHOLDER_HOST, base))
    }

    @Test
    fun `the server the member signed into is ours`() {
        // The case that was broken: an image URL Coil built against the live
        // base would have missed a placeholder-only check and loaded without a
        // session, which after /media went behind auth means no pictures at all.
        assertTrue(isOurHost("roundtable.example.com", base))
    }

    @Test
    fun `the port and path of the base url are not part of the question`() {
        assertTrue(isOurHost("roundtable.example.com", "http://roundtable.example.com:8080/sub/"))
    }

    @Test
    fun `hostnames are not case sensitive`() {
        assertTrue(isOurHost("RoundTable.Example.COM", base))
    }

    @Test
    fun `anybody else is not ours`() {
        // The property the interceptor's comment is about: an external fetch
        // must never carry the session, and must never be able to act on a
        // refusal as though it came from us.
        assertFalse(isOurHost("cdn.example.net", base))
        assertFalse(isOurHost("evil.example.com", base))
    }

    @Test
    fun `a lookalike suffix is not ours`() {
        // Host equality, not endsWith. `roundtable.example.com.evil.test` ends
        // with nothing that matters, but a sloppier check written as a suffix
        // match would hand the cookie straight to it.
        assertFalse(isOurHost("roundtable.example.com.evil.test", base))
        assertFalse(isOurHost("notroundtable.example.com", base))
    }

    @Test
    fun `with no server chosen nothing but the placeholder qualifies`() {
        // Fails closed. There is no session to attach before a server is picked,
        // and a permissive fallback would be a rule that hands the cookie out.
        assertFalse(isOurHost("roundtable.example.com", null))
        assertFalse(isOurHost("roundtable.example.com", ""))
        assertFalse(isOurHost("roundtable.example.com", "not a url"))
        assertTrue(isOurHost(BaseUrlInterceptor.PLACEHOLDER_HOST, null))
    }
}
