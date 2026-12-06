package com.fabledsword.roundtable.ui

import com.fabledsword.roundtable.ui.chat.DraftAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a held attachment knows about itself.
 *
 * Small, because the interesting half is a behaviour the unit layer cannot
 * reach: picking does not send. What IS testable here is the one
 * decision the type encodes — a picture and a file are told apart by whether a
 * name was read, and the composer draws two different chips off that answer.
 */
class DraftAttachmentTest {
    @Test
    fun `a picture carries no name`() {
        // Nothing to show but itself, so nothing is read from the picker.
        val picture = DraftAttachment("content://media/1", name = null)
        assertFalse(picture.isFile)
    }

    @Test
    fun `a file is known by its name`() {
        // The name is the whole of what a file can show before it is sent — and
        // what the server checks its extension against.
        val file = DraftAttachment("content://docs/2", name = "notes.pdf")
        assertTrue(file.isFile)
        assertEquals("notes.pdf", file.name)
    }

    @Test
    fun `the uri survives the round trip as a string`() {
        // Held as a String rather than a Uri so the state class stays free of
        // Android types and testable here at all. The composer parses it back
        // at send, which is the only place it is needed.
        val uri = "content://com.example.provider/tree/primary%3ADownload/document/1"
        assertEquals(uri, DraftAttachment(uri, name = null).uri)
    }
}
