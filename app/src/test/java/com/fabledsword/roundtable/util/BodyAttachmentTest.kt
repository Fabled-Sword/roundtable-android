package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Reading an attached file back out of a body the server rendered.
 *
 * A chat message has no media array, so this parse IS the attachment — get it
 * wrong and a file either disappears from the transcript or turns into a
 * filename that looks like a link and does nothing.
 */
class BodyAttachmentTest {
    private fun anchor(
        id: String = "abc-123",
        name: String = "notes.pdf",
        size: String = "20480",
    ) = """<a class="attachment" href="/api/media/file/$id" download="$name" data-size="$size">$name</a>"""

    @Test
    fun `an attachment carries its name, its address and its size`() {
        val found = inlineAttachments("<p>have a look</p>${anchor()}")

        assertEquals(1, found.size)
        assertEquals("notes.pdf", found[0].filename)
        assertEquals("/api/media/file/abc-123", found[0].href)
        assertEquals(20480L, found[0].byteSize)
    }

    @Test
    fun `several keep their document order`() {
        val html = anchor(id = "one", name = "first.txt") + anchor(id = "two", name = "second.txt")

        assertEquals(listOf("first.txt", "second.txt"), inlineAttachments(html).map { it.filename })
    }

    @Test
    fun `an anchor pointing anywhere but the download route is ignored`() {
        // The server builds this href from the asset id precisely so a body
        // cannot aim an "attachment" at someone else's host. Honouring one here
        // would turn a failure of that guard into a request we made.
        val html = """<a class="attachment" href="https://elsewhere.example/evil.exe">evil.exe</a>"""

        assertTrue(inlineAttachments(html).isEmpty())
    }

    @Test
    fun `an ordinary link is not an attachment`() {
        val html = """<p><a href="https://example.com">a link</a></p>"""

        assertTrue(inlineAttachments(html).isEmpty())
    }

    @Test
    fun `a name written with an ampersand reads back as one`() {
        // The renderer escapes what it writes; leaving it escaped would show
        // "Q1 &amp; Q2.pdf" to a person.
        val html = anchor(name = "Q1 &amp; Q2.pdf")

        assertEquals("Q1 & Q2.pdf", inlineAttachments(html).single().filename)
    }

    @Test
    fun `a body with no size attribute reports zero rather than guessing`() {
        val html = """<a class="attachment" href="/api/media/file/x" download="a.txt">a.txt</a>"""

        assertEquals(0L, inlineAttachments(html).single().byteSize)
    }

    @Test
    fun `stripping leaves the message text and takes the anchor`() {
        val stripped = stripAttachments("<p>have a look</p>${anchor()}")

        assertEquals("<p>have a look</p>", stripped)
    }

    @Test
    fun `stripping an image body is a no-op`() {
        // stripAttachments and stripInlineText each take only their own; a
        // message with both runs through both.
        val html = """<p>hi</p><img src="/media/a.webp">"""

        assertEquals(html, stripAttachments(html))
    }

    @Test
    fun `sizes read the way a person would say them`() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("2.0 MB", formatBytes(2L * 1024 * 1024))
        // Past ten the decimal stops earning its place.
        assertEquals("25 MB", formatBytes(25L * 1024 * 1024))
    }
}
