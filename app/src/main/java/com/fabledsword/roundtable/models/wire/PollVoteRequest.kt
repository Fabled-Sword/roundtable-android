package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Vote on a poll. The server REPLACES the voter's selections with [optionIds],
 *  so an empty list clears the vote. Server: polls/routes.vote. */
@Serializable
data class PollVoteRequest(
    @SerialName("option_ids") val optionIds: List<String>,
)
