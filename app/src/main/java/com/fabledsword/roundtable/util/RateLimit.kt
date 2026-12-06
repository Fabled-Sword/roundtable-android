package com.fabledsword.roundtable.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import kotlin.math.ceil

/**
 * How long to wait, read off a metered refusal — or null when the failure was
 * something else entirely.
 *
 * The endpoints anybody can call to make the server send mail answer 429 with
 * the seconds left on the bucket. Told only "try again", a member presses again
 * at once and is refused again; the number is the whole difference between a
 * wait and a wall. Callers prefix their own noun — what there was too much of
 * is theirs to say, how long is this.
 */
fun Throwable.rateLimitWait(json: Json): String? {
    if ((this as? HttpException)?.code() != HTTP_TOO_MANY) return null
    // A refusal without a number is still a refusal — say so vaguely rather than
    // not at all, since the alternative reads as "the server is broken".
    val minutes = errorJson(json)?.get("retry_after")?.jsonPrimitive?.content
        ?.toLongOrNull()
        ?.let { seconds -> ceil(seconds / SECONDS_PER_MINUTE.toDouble()).toInt() }
    return when {
        minutes == null -> "Try again later."
        minutes <= 1 -> "Try again in a minute."
        else -> "Try again in $minutes minutes."
    }
}

private const val HTTP_TOO_MANY = 429
private const val SECONDS_PER_MINUTE = 60
