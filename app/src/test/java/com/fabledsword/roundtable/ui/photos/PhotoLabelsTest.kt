package com.fabledsword.roundtable.ui.photos

import com.fabledsword.roundtable.models.wire.Photo
import com.fabledsword.roundtable.models.wire.PhotoOrigin
import com.fabledsword.roundtable.util.renditionAtLeast
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * How a gallery names things, and which picture file it reaches for.
 *
 * [originLabel] is the one with teeth: a null origin means the server declined
 * to tell this viewer where a photo came from, and rendering anything at all in
 * that case would confirm a private room exists.
 */
class PhotoLabelsTest {

    private val renditions = mapOf(
        "320" to "/media/a_320.webp",
        "800" to "/media/a_800.webp",
        "1600" to "/media/a_1600.webp",
    )

    @Test
    fun `picks the smallest rendition at or above what was asked for`() {
        assertEquals("/media/a_320.webp", renditionAtLeast(renditions, 320))
        assertEquals("/media/a_800.webp", renditionAtLeast(renditions, 800))
    }

    @Test
    fun `rounds up rather than serving something too small`() {
        assertEquals("/media/a_800.webp", renditionAtLeast(renditions, 400))
    }

    // A small photo has fewer renditions than a big one, so asking for a size it
    // never had must degrade rather than come back empty and render nothing.
    @Test
    fun `falls back to the largest available when the ask is too big`() {
        assertEquals("/media/s_320.webp", renditionAtLeast(mapOf("320" to "/media/s_320.webp"), 1600))
    }

    @Test
    fun `no renditions means no url`() {
        assertNull(renditionAtLeast(emptyMap(), 320))
        assertNull(renditionAtLeast(null, 320))
    }

    @Test
    fun `a channel origin reads as a hashtag`() {
        assertEquals("#hiking", originLabel(PhotoOrigin(roomId = "r1", label = "hiking")))
    }

    // A DM is a person, not a channel, so it must not be hashed.
    @Test
    fun `a dm origin is the person`() {
        assertEquals("Alice", originLabel(PhotoOrigin(roomId = "r1", kind = "dm", label = "Alice")))
    }

    // Several spaces each have a `general`; without the space name they're
    // indistinguishable in a filter row.
    @Test
    fun `a group channel carries its space name`() {
        val origin = PhotoOrigin(roomId = "r1", label = "general", groupName = "Book Club")
        assertEquals("#general · Book Club", originLabel(origin))
    }

    // The whole point: null is "you are not being told", and the caller renders
    // nothing. A placeholder would confirm the room exists.
    @Test
    fun `a withheld origin has no label`() {
        assertNull(originLabel(null))
    }

    @Test
    fun `an origin with no name has no label`() {
        assertNull(originLabel(PhotoOrigin(roomId = "r1", label = null)))
        assertNull(originLabel(PhotoOrigin(roomId = "r1", label = "  ")))
    }

    @Test
    fun `describe names where a photo came from`() {
        // A photo with no createdAt has no age, so the instant is irrelevant
        // here — it is a parameter now because the clock has to be observable
        // where this is DRAWN, not because these cases care.
        val now = Instant.parse("2026-08-23T12:00:00Z")
        assertEquals("Uploaded", describePhoto(Photo(id = "a", source = "direct"), now))
        assertEquals("Shared", describePhoto(Photo(id = "a", source = "shared"), now))
    }
}
