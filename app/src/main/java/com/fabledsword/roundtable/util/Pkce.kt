package com.fabledsword.roundtable.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * PKCE for the native SSO handoff. MUST match the server's `_pkce_challenge`
 * byte-for-byte (auth/oidc.py): the app generates a verifier V, sends
 * challenge=[challenge] as `nsc` to the OIDC start, then proves possession of V
 * at `/native/exchange`. A scheme-hijacking app that steals the one-time code
 * still can't redeem it without V.
 *
 * verifier  = base64url(32 random bytes), no padding
 * challenge = base64url(sha256(verifier ASCII bytes)), no padding  (RFC 7636 S256)
 *
 * Uses java.util.Base64 (API 26+, our minSdk) rather than android.util.Base64 so
 * this stays a pure-JVM object the unit tests can exercise directly.
 */
object Pkce {
    private const val VERIFIER_BYTES = 32

    // URL-safe alphabet (-, _), no '=' padding — mirrors Python urlsafe_b64encode().rstrip("=").
    private val encoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

    fun newVerifier(): String {
        val bytes = ByteArray(VERIFIER_BYTES)
        SecureRandom().nextBytes(bytes)
        return encoder.encodeToString(bytes)
    }

    fun challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return encoder.encodeToString(digest)
    }
}
