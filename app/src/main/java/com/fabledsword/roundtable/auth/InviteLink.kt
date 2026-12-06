package com.fabledsword.roundtable.auth

import com.fabledsword.roundtable.util.normalizeServerUrl
import com.fabledsword.roundtable.util.queryParams
import java.net.URI

/** A tapped invite deep link: which instance to join and the invite token. */
data class InviteLink(
    val server: String,
    val token: String,
)

/**
 * Parses `roundtable://invite?server=<instance-url>&token=<token>` — the one-tap
 * onboarding link the invite email/web page fires. Takes the URI as a String so
 * it stays pure-JVM and unit-testable (MainActivity passes intent.data.toString()).
 * Requires the `invite` host so it can't be confused with the `roundtable://auth`
 * SSO redirect, and needs both a server and a token to be usable.
 */
fun parseInviteLink(uri: String): InviteLink? {
    val parsed = runCatching { URI(uri) }.getOrNull()
    if (parsed == null || !SCHEME.equals(parsed.scheme, ignoreCase = true) || parsed.authority != HOST) {
        return null
    }
    val params = queryParams(parsed.rawQuery)
    // Enforce the same https-only rule as manual entry: a bare host is upgraded,
    // an http:// instance is rejected (parse fails → the invite is ignored).
    val server = params["server"]?.let { normalizeServerUrl(it) }
    val token = params["token"]?.takeIf { it.isNotBlank() }
    return if (server != null && token != null) InviteLink(server = server, token = token) else null
}

private const val SCHEME = "roundtable"
private const val HOST = "invite"
