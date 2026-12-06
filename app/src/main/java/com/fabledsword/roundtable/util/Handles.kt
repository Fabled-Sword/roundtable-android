package com.fabledsword.roundtable.util

/**
 * Client-side handle normalization + validation, mirroring the server's
 * HANDLE_RE (2–20 chars, a–z/0–9/_/-, must start AND end alphanumeric) so the
 * field previews exactly the handle the server will accept. The server remains
 * the source of truth; this just gates the submit button and cleans input.
 */
object Handles {
    const val MAX_LENGTH = 20
    private val VALID = Regex("^[a-z0-9][a-z0-9_-]{0,18}[a-z0-9]$")

    /** Live-normalize typed input: lowercase, drop unsupported chars, cap length. */
    fun slugify(input: String): String =
        input.lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }
            .take(MAX_LENGTH)

    /** True when [handle] satisfies the server's handle rules. */
    fun isValid(handle: String): Boolean = VALID.matches(handle)
}
