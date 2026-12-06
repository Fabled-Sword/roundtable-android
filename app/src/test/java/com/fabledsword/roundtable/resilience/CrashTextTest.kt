package com.fabledsword.roundtable.resilience

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CrashTextTest {

    private val report = CrashReport(
        summary = "java.lang.IllegalStateException: boom",
        detail = "Thread: main\n\njava.lang.IllegalStateException: boom\n\tat a.b.C.d(C.kt:1)",
        kind = "exception",
        atMillis = 1_760_000_000_000,
        version = "2026.10.17.1800",
    )

    @Test
    fun `a report survives the round trip through the file`() {
        assertEquals(report, CrashText.decode(CrashText.encode(report)))
    }

    @Test
    fun `a summary with a line break stays one header line`() {
        val twoLines = report.copy(summary = "first\nsecond")
        assertEquals("first second", CrashText.decode(CrashText.encode(twoLines))?.summary)
    }

    @Test
    fun `a damaged file reads as no crash, not as an error`() {
        assertNull(CrashText.decode("not a crash file"))
        assertNull(CrashText.decode("exception\nnot-a-time\nv\ns\n---\ndetail"))
    }

    @Test
    fun `the summary is the first line of the trace`() {
        val trace = "\njava.lang.IllegalStateException: boom\n\tat x"
        assertEquals("java.lang.IllegalStateException: boom", CrashText.summaryOf(trace))
    }

    @Test
    fun `a long trace keeps what threw and the root cause, and drops the middle`() {
        val long = "HEAD" + "x".repeat(CrashText.MAX_CHARS * 2) + "TAIL"
        val clipped = CrashText.clip(long)
        assertTrue(clipped.startsWith("HEAD"))
        assertTrue(clipped.endsWith("TAIL"))
        assertTrue(clipped.length < CrashText.MAX_CHARS + 100)
    }
}
