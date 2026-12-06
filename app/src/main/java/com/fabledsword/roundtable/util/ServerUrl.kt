package com.fabledsword.roundtable.util

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Normalizes a user- or invite-supplied server address to a canonical https base
 * URL, or null if it can't be one.
 *
 * https is mandatory — Roundtable is never hosted over plain http and cleartext is
 * blocked at the network layer too. A bare host (no scheme) is assumed https; an
 * explicit `http://` scheme is rejected rather than silently upgraded, so a typo'd
 * protocol fails loudly instead of downgrading the connection.
 */
fun normalizeServerUrl(raw: String): String? {
    val trimmed = raw.trim().trimEnd('/')
    val lower = trimmed.lowercase()
    val withScheme = when {
        trimmed.isEmpty() -> null
        lower.startsWith("http://") -> null
        lower.startsWith("https://") -> trimmed
        else -> "https://$trimmed"
    }
    return withScheme?.takeIf { it.toHttpUrlOrNull() != null }
}
