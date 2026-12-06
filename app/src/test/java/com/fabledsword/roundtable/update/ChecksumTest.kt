package com.fabledsword.roundtable.update

import org.junit.jupiter.api.Test
import java.security.MessageDigest
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChecksumTest {
    private val bytes = "an apk".toByteArray()
    private val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    private val hex = digest.joinToString("") { "%02x".format(it) }

    @Test
    fun `the announced digest matches in either case`() {
        assertTrue(checksumMatches(hex, digest))
        assertTrue(checksumMatches(hex.uppercase(), digest))
    }

    @Test
    fun `a different digest is a failed download`() {
        val other = MessageDigest.getInstance("SHA-256").digest("an apk, truncated".toByteArray())
        assertFalse(checksumMatches(hex, other))
    }

    @Test
    fun `no announced digest trusts the download as before`() {
        assertTrue(checksumMatches(null, digest))
    }
}
