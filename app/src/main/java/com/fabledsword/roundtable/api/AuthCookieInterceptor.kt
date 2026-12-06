package com.fabledsword.roundtable.api

import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.SuspensionBus
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything the server says about the session, in the one place every call
 * already passes through.
 *
 * Attaches the stored cookie to Roundtable-server requests and captures
 * Set-Cookie from successful ones (login). Then reads the two answers that are
 * about the session rather than about the request: **401** means it is gone, so
 * the store is cleared; **403 account_suspended** means it is confined, so the
 * root gate is told and sends the member to the one screen they still have.
 *
 * Both live here because both are the server revoking something, and because
 * the host scoping below is what makes either safe — a second interceptor would
 * have to repeat it, and the copy that forgot would let an external image fetch
 * wipe somebody's session.
 *
 * **Two hosts count as ours, not one.** Retrofit builds its calls against
 * [BaseUrlInterceptor.PLACEHOLDER_HOST]; Coil does not — `mediaUrl()` composes
 * an absolute URL against the live base, because Coil keys its memory and disk
 * cache on the URL string it was handed, and a placeholder there would make one
 * cache entry serve two different servers to somebody who switches instances.
 * So an image request arrives already pointing at the real host and would miss
 * a placeholder-only check.
 *
 * That did not matter while `/media/` was public. It does now: the pictures are
 * behind the session like everything else, so the request that fetches one has
 * to carry it. Widening the check here rather than adding an interceptor keeps
 * the property the paragraph above is about — there is still exactly one place
 * that decides what "ours" means, and everything else is still excluded.
 */
@Singleton
class AuthCookieInterceptor @Inject constructor(
    private val authStore: AuthStore,
    private val suspensions: SuspensionBus,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (!isOurHost(original.url.host, authStore.baseUrl.value)) {
            return chain.proceed(original)
        }
        val cookie = authStore.sessionCookie.value
        val request =
            original.newBuilder().apply {
                if (!cookie.isNullOrEmpty()) header("Cookie", cookie)
            }.build()
        val response = chain.proceed(request)
        if (response.code == HTTP_UNAUTHORIZED) {
            authStore.setSessionCookie(null)
        } else if (response.code == HTTP_FORBIDDEN && response.saysSuspended()) {
            suspensions.publish()
        } else if (response.isSuccessful) {
            response.headers("Set-Cookie").firstOrNull()?.let { setCookie ->
                val firstPair = setCookie.substringBefore(';')
                if (firstPair.isNotBlank()) authStore.setSessionCookie(firstPair)
            }
        }
        return response
    }

    /**
     * Whether a 403 is the suspension one.
     *
     * `peekBody` rather than `body.string()`: reading the body here would
     * consume it, and the caller further up would find an empty response where
     * its error copy should be. Capped, because this runs on every refusal and
     * the answer is in the first few dozen bytes of a small JSON object.
     *
     * A substring match rather than a parse. The slug is distinctive enough
     * that nothing else in an error body contains it, and a JSON parser in an
     * OkHttp interceptor is a dependency and a failure mode bought for one
     * comparison.
     */
    private fun Response.saysSuspended(): Boolean =
        runCatching { peekBody(SLUG_PEEK_BYTES).string().contains(SUSPENDED_SLUG) }
            .getOrDefault(false)

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val SLUG_PEEK_BYTES = 512L
        // Mirrors the server's own wording — app.py returns exactly this, and
        // its comment says the clients are meant to read it.
        const val SUSPENDED_SLUG = "account_suspended"
    }
}

/**
 * Whether a request is going to the server the member signed into.
 *
 * A free function rather than a method because it is the whole of the security
 * decision this file makes, and it is worth being able to test it directly —
 * [AuthStore] needs a DataStore and a scope to exist, which is a lot of
 * scaffolding to stand up in order to ask one question about two strings.
 *
 * Two hosts qualify. [BaseUrlInterceptor.PLACEHOLDER_HOST] covers everything
 * Retrofit builds. The live base URL's host covers what Coil fetches, which is
 * composed against the real address on purpose (see the class comment).
 *
 * Compared host-only and case-insensitively — the scheme and port are not part
 * of the question, and hostnames are not case-sensitive.
 *
 * **Fails closed.** A null, blank or unparseable base URL matches nothing:
 * before a server has been chosen there is no session to attach anyway, and a
 * permissive fallback here would be a rule that hands the cookie to whoever
 * happens to be asking.
 */
internal fun isOurHost(host: String, baseUrl: String?): Boolean {
    if (host.equals(BaseUrlInterceptor.PLACEHOLDER_HOST, ignoreCase = true)) return true
    // `base == null` is the fail-closed case, folded into the result rather than
    // taken as a third early return: detekt caps a function at two, and the
    // elvis-return spelling is what put this one over.
    val base = baseUrl?.toHttpUrlOrNull()
    return base != null && host.equals(base.host, ignoreCase = true)
}
