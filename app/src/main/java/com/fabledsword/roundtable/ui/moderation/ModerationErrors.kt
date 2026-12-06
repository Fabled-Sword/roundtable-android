package com.fabledsword.roundtable.ui.moderation

import retrofit2.HttpException

/*
 * What a refused moderation action means, in one place.
 *
 * Three queues would otherwise each grow their own translation of the same
 * three statuses, and they would drift — the 403 in particular, which is the
 * one a moderator is most likely to meet and the one most easily written as
 * "request failed".
 */

/** The server's answer, turned into something with a next action in it. */
internal fun moderationError(failure: Throwable, fallback: String): String =
    when ((failure as? HttpException)?.code()) {
        // The queue was reachable and the act was not. Capabilities are
        // per-queue, so this is a real state rather than a bug.
        HTTP_FORBIDDEN -> "You don't have permission to do that."
        // Somebody else got there first — every 409 on this surface means the
        // row moved out from under you, whether it was already decided or the
        // handle was taken meanwhile.
        HTTP_CONFLICT -> "Somebody already handled that. Refresh to see it."
        HTTP_NOT_FOUND -> "That's gone now."
        else -> fallback
    }

private const val HTTP_FORBIDDEN = 403
private const val HTTP_NOT_FOUND = 404
private const val HTTP_CONFLICT = 409
