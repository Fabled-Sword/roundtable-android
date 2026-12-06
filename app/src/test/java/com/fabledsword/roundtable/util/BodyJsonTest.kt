package com.fabledsword.roundtable.util

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BodyJsonTest {
    @Test
    fun `a single line becomes one paragraph with a text node`() {
        val doc = composeBodyJson("hello world")
        assertEquals("doc", doc["type"]!!.jsonPrimitive.content)
        val content = doc["content"]!!.jsonArray
        assertEquals(1, content.size)
        val para = content[0].jsonObject
        assertEquals("paragraph", para["type"]!!.jsonPrimitive.content)
        val text = para["content"]!!.jsonArray[0].jsonObject
        assertEquals("text", text["type"]!!.jsonPrimitive.content)
        assertEquals("hello world", text["text"]!!.jsonPrimitive.content)
    }

    @Test
    fun `each newline yields its own paragraph`() {
        val content = composeBodyJson("first\nsecond")["content"]!!.jsonArray
        assertEquals(2, content.size)
        assertEquals("first", firstText(content, 0))
        assertEquals("second", firstText(content, 1))
    }

    @Test
    fun `a blank line is an empty paragraph with no content`() {
        val content = composeBodyJson("a\n\nb")["content"]!!.jsonArray
        assertEquals(3, content.size)
        val empty = content[1].jsonObject
        assertEquals("paragraph", empty["type"]!!.jsonPrimitive.content)
        assertNull(empty["content"])
    }

    @Test
    fun `empty text is still a valid doc with one empty paragraph`() {
        val doc = composeBodyJson("")
        assertEquals("doc", doc["type"]!!.jsonPrimitive.content)
        val content = doc["content"]!!.jsonArray
        assertEquals(1, content.size)
        assertNull(content[0].jsonObject["content"])
    }

    @Test
    fun `image media ids become image nodes after the paragraphs`() {
        val content = composeBodyJson("hi", listOf("m1", "m2"))["content"]!!.jsonArray
        assertEquals(3, content.size)
        assertEquals("paragraph", content[0].jsonObject["type"]!!.jsonPrimitive.content)
        val image = content[1].jsonObject
        assertEquals("image", image["type"]!!.jsonPrimitive.content)
        assertEquals("m1", image["attrs"]!!.jsonObject["mediaId"]!!.jsonPrimitive.content)
        assertEquals("m2", content[2].jsonObject["attrs"]!!.jsonObject["mediaId"]!!.jsonPrimitive.content)
    }

    @Test
    fun `imageMediaIds pulls image node ids in order and is empty for null`() {
        val doc = composeBodyJson("hi", listOf("m1", "m2"))
        assertEquals(listOf("m1", "m2"), imageMediaIds(doc))
        assertTrue(imageMediaIds(null).isEmpty())
    }

    @Test
    fun `hashtags are extracted lowercased, de-duped, in first-seen order`() {
        assertEquals(
            listOf("kotlin", "android"),
            extractHashtags("Loving #Kotlin and #android and #KOTLIN again"),
        )
    }

    @Test
    fun `a hash mid-word is not a hashtag`() {
        assertTrue(extractHashtags("email me at a#b or c#d").isEmpty())
    }

    @Test
    fun `hashtags may contain hyphens and follow punctuation`() {
        assertEquals(listOf("web-dev", "news"), extractHashtags("(#web-dev) and #news!"))
    }

    private fun firstText(
        content: JsonArray,
        index: Int,
    ): String = content[index].jsonObject["content"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
}
