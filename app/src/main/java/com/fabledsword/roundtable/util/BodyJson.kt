package com.fabledsword.roundtable.util

import com.fabledsword.roundtable.chat.mentionRuns
import com.fabledsword.roundtable.models.wire.MentionItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonArrayBuilder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Builds the canonical TipTap/ProseMirror `body_json` document the Roundtable
 * server accepts for posts and chat messages. The server validates
 * only that the root is `{"type":"doc", ...}` under a size cap, then renders safe
 * HTML from a known node vocabulary (`content/bodies.py` + `posts/render.py`).
 *
 * One `paragraph` per input line, its text split into runs carrying whatever
 * marks the typed delimiters asked for (see MarkedRun.kt) and whatever mentions
 * were picked, followed by an `image` node per entry
 * in [imageMediaIds] and a `fileAttachment` node per entry in [fileMediaIds]
 * (both uploaded via /api/media/upload — the server resolves each `mediaId`).
 * `#hashtags` are left inline as plain text — the server linkifies them — while
 * [extractHashtags] pulls the same tokens out for the post's separate `tags`
 * field.
 *
 * A file carries only its id. The name and the download address are the
 * server's to fill in when it renders (`posts/render.py::_render_file`), which
 * is what stops a body pointing an "attachment" at somebody else's URL.
 */
fun composeBodyJson(
    text: String,
    imageMediaIds: List<String> = emptyList(),
    fileMediaIds: List<String> = emptyList(),
    mentions: Collection<MentionItem> = emptyList(),
    forwardMessageId: String? = null,
): JsonObject =
    buildJsonObject {
        put("type", "doc")
        putJsonArray("content") {
            text.split('\n').forEach { line -> add(paragraphNode(line, mentions)) }
            imageMediaIds.forEach { id -> add(mediaNode("image", id)) }
            fileMediaIds.forEach { id -> add(mediaNode("fileAttachment", id)) }
            // An ID and nothing else. Who said it, where, when, and the words
            // are filled in by the server from the row it quotes — a forward
            // this client could describe would be one anybody could forge.
            forwardMessageId?.let { id -> add(forwardNode(id)) }
        }
    }

private fun forwardNode(messageId: String): JsonObject =
    buildJsonObject {
        put("type", "forwardedMessage")
        putJsonObject("attrs") { put("messageId", messageId) }
    }

private fun mediaNode(type: String, mediaId: String): JsonObject =
    buildJsonObject {
        put("type", type)
        putJsonObject("attrs") {
            put("mediaId", mediaId)
        }
    }

private fun paragraphNode(line: String, mentions: Collection<MentionItem>): JsonObject =
    buildJsonObject {
        put("type", "paragraph")
        if (line.isNotEmpty()) {
            putJsonArray("content") {
                // Split into text and mention nodes. The runs are found by
                // matching the LABELS that were actually picked — see
                // chat/MentionText.kt for why that beats tracking offsets.
                // Marks are parsed on the text BETWEEN mentions, never across
                // one: a mention is matched by its label, and a `**` on either
                // side of it must not swallow the chip in the middle.
                var cursor = 0
                for (run in mentionRuns(line, mentions)) {
                    if (run.start > cursor) addMarked(line.substring(cursor, run.start))
                    add(mentionNode(run.item))
                    cursor = run.end
                }
                if (cursor < line.length) addMarked(line.substring(cursor))
            }
        }
    }

/** A mention of a person or of a role. Only the id travels: the server renders
 *  the name and (for a role) the colour from its own stored row, which is what
 *  stops a body dressing an arbitrary word up as somebody else. */
private fun mentionNode(item: MentionItem): JsonObject =
    buildJsonObject {
        put("type", if (item.isRole) "roleMention" else "mention")
        putJsonObject("attrs") {
            put("id", item.id)
            put("label", item.label)
        }
    }

/** Text runs for [segment], with `**bold**` and friends turned into marks. */
private fun JsonArrayBuilder.addMarked(segment: String) {
    markedRuns(segment).forEach { run -> if (run.text.isNotEmpty()) add(textNode(run)) }
}

private fun textNode(run: MarkedRun): JsonObject =
    buildJsonObject {
        put("type", "text")
        put("text", run.text)
        if (run.marks.isNotEmpty()) {
            putJsonArray("marks") {
                run.marks.forEach { mark -> add(buildJsonObject { put("type", mark) }) }
            }
        }
    }

/**
 * Extracts `#hashtag` tokens from composed text for the post's `tags` field,
 * lowercased and de-duped in first-seen order and bounded to [MAX_TAGS_PER_POST].
 * The pattern mirrors the server's ([a-z0-9_-], not mid-word) so the tags we send
 * match the ones it linkifies in the rendered body. The server normalizes again.
 */
fun extractHashtags(text: String): List<String> {
    val tags = LinkedHashSet<String>()
    for (match in HASHTAG_PATTERN.findAll(text)) {
        tags.add(match.groupValues[1].lowercase())
        if (tags.size >= MAX_TAGS_PER_POST) break
    }
    return tags.toList()
}

private val HASHTAG_PATTERN = Regex("(?<!\\w)#(\\w[\\w-]{0,63})")
private const val MAX_TAGS_PER_POST = 30

/**
 * The `mediaId`s of every image node in a stored `body_json` doc, in document
 * order. Used to preserve a post's images when the plain-text composer re-opens
 * it for editing (the server rebuilds media from the edited body's image nodes).
 */
fun imageMediaIds(bodyJson: JsonObject?): List<String> {
    if (bodyJson == null) return emptyList()
    val ids = mutableListOf<String>()
    collectImageIds(bodyJson, ids)
    return ids
}

private fun collectImageIds(node: JsonObject, out: MutableList<String>) {
    if ((node["type"] as? JsonPrimitive)?.content == "image") {
        ((node["attrs"] as? JsonObject)?.get("mediaId") as? JsonPrimitive)?.content?.let(out::add)
    }
    (node["content"] as? JsonArray)?.forEach { child ->
        (child as? JsonObject)?.let { collectImageIds(it, out) }
    }
}
