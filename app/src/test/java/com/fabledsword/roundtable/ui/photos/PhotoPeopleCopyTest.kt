package com.fabledsword.roundtable.ui.photos

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What the app says when someone can't be added to a photo, and before someone
 * is taken out of one.
 *
 * These four refusals are the feature's whole surface, and one of them is
 * permanent — so the copy is a pure function rather than something built inline
 * where nothing could check it.
 */
class PhotoPeopleCopyTest {

    private fun body(raw: String): JsonObject = Json.parseToJsonElement(raw).jsonObject

    @Test
    fun `explains the permanent refusal, and which kind it is`() {
        val self = addPersonMessage(body("""{"error":"removed_from_photo","self_removed":true}"""))
        val other = addPersonMessage(body("""{"error":"removed_from_photo","self_removed":false}"""))
        assertTrue(self.contains("took themselves out"))
        assertTrue(other.contains("were removed"))
        assertTrue(self.contains("can't be added back"))
        assertTrue(other.contains("can't be added back"))
    }

    // Told apart, the endpoint would answer membership questions about private
    // rooms one name at a time. Copy that helpfully distinguishes them would
    // undo exactly what the API withholds.
    @Test
    fun `keeps 'no such person' and 'they cannot see it' in one answer`() {
        val message = addPersonMessage(body("""{"error":"cannot_add"}"""))
        assertEquals("They can't be added to this photo.", message)
        for (word in listOf("exist", "member", "room", "group", "channel")) {
            assertFalse(message.lowercase().contains(word))
        }
    }

    @Test
    fun `names the harmless case plainly`() {
        assertTrue(addPersonMessage(body("""{"error":"already_added"}""")).contains("already in this photo"))
    }

    // A network failure has no body at all, and server codes outlive app
    // releases — both must read as something true rather than blank.
    @Test
    fun `degrades for a missing body or an unknown code`() {
        val fallback = "Couldn't add them. Try again."
        assertEquals(fallback, addPersonMessage(null))
        assertEquals(fallback, addPersonMessage(body("{}")))
        assertEquals(fallback, addPersonMessage(body("""{"error":"code_from_the_future"}""")))
    }

    // The tombstone is the entire consent model, so both warnings have to say
    // that nobody can put the name back — including whoever is tapping, who
    // might reasonably assume they can undo their own mistake.
    @Test
    fun `warns that a removal cannot be undone by anyone`() {
        for (self in listOf(true, false)) {
            assertTrue(removalWarning(self).contains("won't be able to be added back"))
            assertTrue(removalWarning(self).contains("anyone"))
        }
        assertTrue(removalWarning(self = true).startsWith("You"))
        assertTrue(removalWarning(self = false).startsWith("They"))
    }
}
