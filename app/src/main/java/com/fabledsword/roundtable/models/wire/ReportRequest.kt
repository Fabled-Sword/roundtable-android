package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Flag content for moderators. [category] is one of spam/harassment/inappropriate/
 *  misinformation/other; [note] optional (≤1000). Server: content/report_routes. */
@Serializable
data class ReportRequest(
    @SerialName("target_type") val targetType: String,
    @SerialName("target_id") val targetId: String,
    val category: String,
    val note: String? = null,
)
