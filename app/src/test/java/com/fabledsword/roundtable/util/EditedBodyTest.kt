package com.fabledsword.roundtable.util

import com.fabledsword.roundtable.models.wire.MentionItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Rewriting a message without destroying what is in it.
 *
 * The failure these guard is silent: the phone's composer holds text, so an
 * edit that sent a doc of paragraphs would replace the message's pictures,
 * files and mentions with nothing. A doc of paragraphs is a perfectly valid
 * message, so nothing would fail and nobody would be told.
 */
class EditedBodyTest {

    private fun doc(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

    private fun JsonObject.types(): List<String> =
        (this["content"] as? JsonArray).orEmpty().mapNotNull {
            ((it as? JsonObject)?.get("type") as? JsonPrimitive)?.content
        }

    @Test
    fun `a picture survives an edit of the words around it`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"look at this"}]},
                 {"type":"image","attrs":{"mediaId":"m1"}}
               ]}""",
        )
        val edited = editedBodyJson(original, "look at THIS")
        assertEquals(listOf("paragraph", "image"), edited.types())
    }

    @Test
    fun `a covered picture stays covered`() {
        // The attribute rides along without this code knowing it exists, which
        // is the point of carrying nodes across rather than rebuilding them.
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"spoilers"}]},
                 {"type":"image","attrs":{"mediaId":"m1","spoiler":true}}
               ]}""",
        )
        val edited = editedBodyJson(original, "spoilers!")
        val image = (edited["content"] as JsonArray)[1] as JsonObject
        val attrs = image["attrs"] as JsonObject
        assertEquals("true", (attrs["spoiler"] as JsonPrimitive).content)
        assertEquals("m1", (attrs["mediaId"] as JsonPrimitive).content)
    }

    @Test
    fun `a file survives too`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"the map"}]},
                 {"type":"fileAttachment","attrs":{"mediaId":"f1"}}
               ]}""",
        )
        assertEquals(listOf("paragraph", "fileAttachment"), editedBodyJson(original, "the map!").types())
    }

    @Test
    fun `a link card is dropped, because the server makes a new one`() {
        // Editing re-enqueues the unfurl backfill, so a card comes back from the
        // links still in the text. Keeping the old one would leave a card for a
        // link somebody just removed.
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"see example.com"}]},
                 {"type":"linkCard","attrs":{"href":"https://example.com"}}
               ]}""",
        )
        assertEquals(listOf("paragraph"), editedBodyJson(original, "never mind").types())
    }

    @Test
    fun `the words themselves are actually replaced`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"before"}]}
               ]}""",
        )
        val edited = editedBodyJson(original, "after")
        val para = (edited["content"] as JsonArray)[0] as JsonObject
        val text = ((para["content"] as JsonArray)[0] as JsonObject)["text"] as JsonPrimitive
        assertEquals("after", text.content)
    }

    @Test
    fun `an edit still carries marks`() {
        val edited = editedBodyJson(null, "say **that**")
        val para = (edited["content"] as JsonArray)[0] as JsonObject
        val runs = para["content"] as JsonArray
        assertEquals(2, runs.size)
        assertTrue((runs[1] as JsonObject)["marks"] != null)
    }

    @Test
    fun `a message from before the server sent its doc still edits`() {
        // Worth keeping working rather than refusing: the alternative is a
        // member who cannot fix a typo at all.
        assertEquals(listOf("paragraph"), editedBodyJson(null, "still fine").types())
    }

    @Test
    fun `mentions are read back out of a stored doc`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[
                   {"type":"text","text":"hey "},
                   {"type":"mention","attrs":{"id":"u1","label":"Ana"}},
                   {"type":"text","text":" and "},
                   {"type":"roleMention","attrs":{"id":"r1","label":"Organisers"}}
                 ]}
               ]}""",
        )
        val found = mentionsIn(original)
        assertEquals(listOf("Ana", "Organisers"), found.map { it.label })
        assertEquals(listOf("u1", "r1"), found.map { it.id })
        assertEquals(listOf(false, true), found.map { it.isRole })
    }

    @Test
    fun `a seeded mention is written back as a mention node`() {
        // The round trip that keeps `@Ana` a link instead of quietly becoming
        // the words "@Ana" the moment somebody fixes a typo.
        val edited = editedBodyJson(
            null,
            "hey @Ana",
            listOf(MentionItem(id = "u1", label = "Ana")),
        )
        val para = (edited["content"] as JsonArray)[0] as JsonObject
        val nodes = (para["content"] as JsonArray).map {
            ((it as JsonObject)["type"] as JsonPrimitive).content
        }
        assertTrue("mention" in nodes)
    }

    @Test
    fun `covering a picture changes the picture and nothing else`() {
        // The words are handed back exactly as stored — covering a picture must
        // not rebuild the paragraphs, or it would be doing the very thing the
        // edit fix was about.
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[
                   {"type":"text","text":"loud","marks":[{"type":"bold"}]},
                   {"type":"mention","attrs":{"id":"u1","label":"Ana"}}
                 ]},
                 {"type":"image","attrs":{"mediaId":"m1"}}
               ]}""",
        )
        val covered = withPicturesCovered(original, true)!!
        assertEquals(original["content"]!!.jsonArray[0], covered["content"]!!.jsonArray[0])
        val attrs = (covered["content"]!!.jsonArray[1] as JsonObject)["attrs"] as JsonObject
        assertEquals("true", (attrs["spoiler"] as JsonPrimitive).content)
        assertEquals("m1", (attrs["mediaId"] as JsonPrimitive).content)
    }

    @Test
    fun `uncovering puts it back`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"image","attrs":{"mediaId":"m1","spoiler":true}}
               ]}""",
        )
        assertTrue(picturesCovered(original))
        val shown = withPicturesCovered(original, false)!!
        assertTrue(!picturesCovered(shown))
    }

    @Test
    fun `a message with no picture offers nothing to cover`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"paragraph","content":[{"type":"text","text":"just words"}]}
               ]}""",
        )
        assertTrue(!hasPicture(original))
        assertTrue(!hasPicture(null))
        // And "covered" is false rather than vacuously true for an empty set —
        // otherwise a text-only message would offer "Uncover picture".
        assertTrue(!picturesCovered(original))
    }

    @Test
    fun `every picture is covered together`() {
        val original = doc(
            """{"type":"doc","content":[
                 {"type":"image","attrs":{"mediaId":"m1"}},
                 {"type":"image","attrs":{"mediaId":"m2","spoiler":true}}
               ]}""",
        )
        // Mixed: not all covered, so the action reads "Cover" and covers both.
        assertTrue(!picturesCovered(original))
        assertTrue(picturesCovered(withPicturesCovered(original, true)!!))
    }

    @Test
    fun `no original means nothing is carried, not a crash`() {
        assertEquals(emptyList<MentionItem>(), mentionsIn(null))
    }
}
