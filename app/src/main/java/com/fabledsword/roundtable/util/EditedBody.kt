package com.fabledsword.roundtable.util

import com.fabledsword.roundtable.models.wire.MentionItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/*
 * Rewriting a message without destroying what is in it.
 *
 * The phone's composer holds text, so an edit that sent `composeBodyJson(text)`
 * alone would silently replace the message's pictures, files and mentions with
 * nothing. A doc of paragraphs is a perfectly valid message, so nothing would
 * fail and nobody would be told.
 *
 * The answer is not to make the field hold pictures. It is to change only what the
 * field is FOR: the paragraphs are rebuilt from the text, and every other block
 * in the original document is carried across untouched — same nodes, same order,
 * same attributes. A covered picture stays covered because its `spoiler` rides
 * along with it, without this code knowing that attribute exists.
 */

/** Blocks that survive an edit as they are. A `linkCard` deliberately does not:
 *  the server re-enqueues the unfurl backfill on every edit, so a card comes back
 *  from whatever links are still in the new text — and keeping the old one would
 *  leave a card for a link somebody just removed. */
private val CARRIED_BLOCKS = setOf("image", "fileAttachment", "horizontalRule")

/**
 * The document to send for an edit: [text] as the new paragraphs, everything
 * else from [original] as it was.
 *
 * With no [original] — a message from before the server sent its stored doc —
 * this is the old behaviour, and the old loss. That case is worth keeping
 * working rather than refusing the edit: the alternative is a member who cannot
 * fix a typo at all.
 */
fun editedBodyJson(
    original: JsonObject?,
    text: String,
    mentions: Collection<MentionItem> = emptyList(),
): JsonObject {
    val carried = (original?.get("content") as? JsonArray)
        ?.filterIsInstance<JsonObject>()
        ?.filter { (it["type"] as? JsonPrimitive)?.content in CARRIED_BLOCKS }
        .orEmpty()
    val rewritten = composeBodyJson(text, mentions = mentions)
    val paragraphs = (rewritten["content"] as? JsonArray).orEmpty()
    return buildJsonObject {
        put("type", "doc")
        putJsonArray("content") {
            paragraphs.forEach { add(it) }
            carried.forEach { add(it) }
        }
    }
}

/**
 * The mentions already in a stored document.
 *
 * Seeds the composer when an edit opens, because its mention set is otherwise
 * whatever was picked THIS session — empty. Without this, `@Ana` survives the
 * round trip as text and quietly loses its link, which reads as the mention
 * having been removed on purpose.
 */
fun mentionsIn(bodyJson: JsonObject?): List<MentionItem> {
    val out = mutableListOf<MentionItem>()
    if (bodyJson != null) collectMentions(bodyJson, out)
    return out
}

private fun collectMentions(node: JsonObject, out: MutableList<MentionItem>) {
    val type = (node["type"] as? JsonPrimitive)?.content
    if (type == "mention" || type == "roleMention") {
        val attrs = node["attrs"] as? JsonObject
        val id = (attrs?.get("id") as? JsonPrimitive)?.content
        val label = (attrs?.get("label") as? JsonPrimitive)?.content
        if (id != null && label != null) {
            // `isRole` is derived from `type`, not set — see MentionItem.
            val kind = if (type == "roleMention") MentionItem.TYPE_ROLE else MentionItem.TYPE_USER
            out += MentionItem(type = kind, id = id, label = label)
        }
    }
    (node["content"] as? JsonArray)?.forEach { child ->
        (child as? JsonObject)?.let { collectMentions(it, out) }
    }
}

/*
 * Covering a picture, on a client whose composer holds only text.
 *
 * `spoiler` is an ATTRIBUTE on the image node, not one of the inline marks — so
 * neither the formatting row nor a `||…||` convention can reach it. The web does
 * it with the same button as the text mark (`toggleSpoiler` checks
 * `isActive("image")` first); the phone has no selectable picture to point at,
 * so it is an action on the message instead.
 *
 * This edits the document in place rather than going through `editedBodyJson`:
 * covering a picture should not touch a single word, and rebuilding the
 * paragraphs from flattened text to change an image attribute would be doing
 * the very thing 2771 was about.
 */

/** Whether [bodyJson] holds a picture that could be covered or uncovered. */
fun hasPicture(bodyJson: JsonObject?): Boolean = imageNodes(bodyJson).isNotEmpty()

/** Whether every picture in [bodyJson] is already covered. Every, not any: the
 *  action reads "Uncover" only when there is nothing left to cover. */
fun picturesCovered(bodyJson: JsonObject?): Boolean {
    val images = imageNodes(bodyJson)
    return images.isNotEmpty() && images.all { isCovered(it) }
}

/** [bodyJson] with every picture covered (or uncovered), and nothing else
 *  touched — same paragraphs, same marks, same mentions, same order. */
fun withPicturesCovered(bodyJson: JsonObject?, covered: Boolean): JsonObject? {
    // A doc with no `content` is handed back untouched rather than rebuilt —
    // there is nothing to cover, and reconstructing it would be a change made
    // for no reason.
    val content = bodyJson?.get("content") as? JsonArray
    return if (content == null) {
        bodyJson
    } else {
        buildJsonObject {
            bodyJson.forEach { (key, value) -> if (key != "content") put(key, value) }
            putJsonArray("content") {
                content.forEach { node ->
                    val obj = node as? JsonObject
                    add(if (obj != null && isImage(obj)) withSpoiler(obj, covered) else node)
                }
            }
        }
    }
}

private fun withSpoiler(image: JsonObject, on: Boolean): JsonObject =
    buildJsonObject {
        image.forEach { (key, value) -> if (key != "attrs") put(key, value) }
        putJsonObject("attrs") {
            (image["attrs"] as? JsonObject)?.forEach { (key, value) ->
                if (key != "spoiler") put(key, value)
            }
            put("spoiler", on)
        }
    }

private fun imageNodes(bodyJson: JsonObject?): List<JsonObject> =
    (bodyJson?.get("content") as? JsonArray)
        ?.filterIsInstance<JsonObject>()
        ?.filter { isImage(it) }
        .orEmpty()

private fun isImage(node: JsonObject): Boolean =
    (node["type"] as? JsonPrimitive)?.content == "image"

private fun isCovered(node: JsonObject): Boolean =
    ((node["attrs"] as? JsonObject)?.get("spoiler") as? JsonPrimitive)?.content == "true"
