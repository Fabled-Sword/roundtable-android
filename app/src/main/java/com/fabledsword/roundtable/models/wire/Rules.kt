package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One community rule (ordered by [position]; [highlighted] ones are emphasized). */
@Serializable
data class Rule(
    val id: String,
    val title: String = "",
    val body: String = "",
    val position: Int = 0,
    val highlighted: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
)

/**
 * The rules list plus ack state. [needsAck] is true when the rules changed since
 * the viewer last acknowledged them ([version] bumped) — drives the feed banner.
 */
@Serializable
data class RulesPage(
    val items: List<Rule> = emptyList(),
    val version: Int = 0,
    @SerialName("needs_ack") val needsAck: Boolean = false,
)

/** Response to acknowledging the current rules version. */
@Serializable
data class RulesAck(
    val version: Int = 0,
    @SerialName("needs_ack") val needsAck: Boolean = false,
)
