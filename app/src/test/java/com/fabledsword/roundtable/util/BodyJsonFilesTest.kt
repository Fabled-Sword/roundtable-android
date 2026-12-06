package com.fabledsword.roundtable.util

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

/**
 * The body document a file send produces.
 *
 * Its own class rather than more of [BodyJsonTest], which is at detekt's
 * eleven-per-file ceiling — and these are about one thing: what distinguishes
 * an attached file from an attached picture on the wire.
 */
class BodyJsonFilesTest {
    @Test
    fun `file media ids become fileAttachment nodes`() {
        // The node type is the whole difference between a picture and a
        // download: the server renders `image` as an <img> and `fileAttachment`
        // as an anchor it addresses itself. Send the wrong one and a PDF tries
        // to draw.
        val content = composeBodyJson("here", fileMediaIds = listOf("f1"))["content"]!!.jsonArray
        assertEquals(2, content.size)
        val file = content[1].jsonObject
        assertEquals("fileAttachment", file["type"]!!.jsonPrimitive.content)
        assertEquals("f1", file["attrs"]!!.jsonObject["mediaId"]!!.jsonPrimitive.content)
    }

    @Test
    fun `pictures come before files when a message carries both`() {
        val content = composeBodyJson("both", listOf("m1"), listOf("f1"))["content"]!!.jsonArray
        assertEquals(
            listOf("paragraph", "image", "fileAttachment"),
            content.map { it.jsonObject["type"]!!.jsonPrimitive.content },
        )
    }

    @Test
    fun `a file node carries nothing but its id`() {
        // Not the name, and not a URL. The server builds both when it renders
        // (posts/render.py::_render_file), which is what stops a body pointing
        // an "attachment" at somebody else's address.
        val file = composeBodyJson("", fileMediaIds = listOf("f1"))["content"]!!.jsonArray[1]
        assertEquals(setOf("mediaId"), file.jsonObject["attrs"]!!.jsonObject.keys)
    }
}
