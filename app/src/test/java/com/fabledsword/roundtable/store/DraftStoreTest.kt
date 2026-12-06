package com.fabledsword.roundtable.store

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals

/**
 * A draft is a promise that leaving a room doesn't throw away what you typed.
 * Every case here is one that breaks the promise quietly.
 *
 * Against a real DataStore in a temp directory rather than a fake: the whole
 * point of this class is that the text is on DISK afterwards, and a fake would
 * assert only that the code calls itself.
 */
class DraftStoreTest {

    @TempDir
    lateinit var tmp: File

    private lateinit var drafts: DraftStore

    @BeforeEach
    fun setUp() {
        drafts = DraftStore(
            PreferenceDataStoreFactory.create(produceFile = { File(tmp, "test.preferences_pb") }),
        )
    }

    @AfterEach
    fun tearDown() {
        tmp.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun `a half-written message comes back`() = runTest {
        drafts.save("room-1", "half a thought")
        assertEquals("half a thought", drafts.load("room-1"))
    }

    @Test
    fun `rooms keep their own`() = runTest {
        drafts.save("room-1", "for one")
        drafts.save("room-2", "for two")
        assertEquals("for one", drafts.load("room-1"))
        assertEquals("for two", drafts.load("room-2"))
    }

    @Test
    fun `a room never typed in has nothing`() = runTest {
        assertEquals("", drafts.load("never-opened"))
    }

    @Test
    fun `emptying the composer clears what was stored`() = runTest {
        // Otherwise every room ever opened keeps an entry forever, and the
        // composer spends its life restoring nothing.
        drafts.save("room-1", "typed then deleted")
        drafts.save("room-1", "")
        assertEquals("", drafts.load("room-1"))
    }

    @Test
    fun `whitespace alone is nothing, not a draft`() = runTest {
        drafts.save("room-1", "   \n ")
        assertEquals("", drafts.load("room-1"))
    }

    @Test
    fun `sending forgets it`() = runTest {
        drafts.save("room-1", "sent")
        drafts.clear("room-1")
        assertEquals("", drafts.load("room-1"))
    }
}
