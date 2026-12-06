package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One version of a post or chat message. Server: content/routes.py::history.
 *
 * The chain is past revisions oldest-first, then the live body with
 * [current] set — so the list always has at least one entry, and a length of
 * one means "never edited" rather than "no history recorded".
 */
@Serializable
data class ContentVersion(
    @SerialName("body_html") val bodyHtml: String = "",
    val at: String? = null,
    val author: Author? = null,
    val current: Boolean = false,
)

@Serializable
data class ContentHistory(val items: List<ContentVersion> = emptyList())
