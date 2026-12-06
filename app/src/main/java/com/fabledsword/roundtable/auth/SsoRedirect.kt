package com.fabledsword.roundtable.auth

import com.fabledsword.roundtable.util.queryParams
import java.net.URI

/** Outcome of the native SSO handoff, decoded from the `roundtable://auth` redirect. */
sealed interface SsoRedirectResult {
    /** Login success: a short-lived one-time code to swap for a session at `/native/exchange`. */
    data class Code(val value: String) : SsoRedirectResult

    /** Login failure: a server error slug (e.g. `invite_required`, `account_suspended`). */
    data class Error(val code: String) : SsoRedirectResult

    /** Link success: a one-time code to redeem at `/native/link-exchange` (attaches
     *  the just-authenticated provider identity to the signed-in account). */
    data class LinkCode(val value: String) : SsoRedirectResult

    /** Link failure: a server error slug (e.g. `already_linked_elsewhere`). */
    data class LinkError(val code: String) : SsoRedirectResult
}

/**
 * Parses the server's custom-scheme redirect (`roundtable://auth?code=…` /
 * `?error=…`). Takes the URI as a String so this stays pure-JVM (android.net.Uri
 * is unavailable in unit tests); MainActivity passes `intent.data.toString()`.
 * The `roundtable` scheme is app-owned and registered only for this redirect, so
 * matching the scheme is the trust boundary — the host isn't re-checked.
 */
object SsoRedirect {
    private const val SCHEME = "roundtable"

    fun parse(uri: String): SsoRedirectResult? {
        val parsed = runCatching { URI(uri) }.getOrNull()
        if (parsed == null || !SCHEME.equals(parsed.scheme, ignoreCase = true)) return null
        val params = queryParams(parsed.rawQuery)
        return params["code"]?.let { SsoRedirectResult.Code(it) }
            ?: params["link_code"]?.let { SsoRedirectResult.LinkCode(it) }
            ?: params["error"]?.let { SsoRedirectResult.Error(it) }
            ?: params["link_error"]?.let { SsoRedirectResult.LinkError(it) }
    }
}
