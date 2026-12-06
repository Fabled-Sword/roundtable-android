package com.fabledsword.roundtable.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

/**
 * The whole error object from a failed response, or null.
 *
 * **Read it once.** `errorBody().string()` consumes the stream, so calling this
 * and [errorSlug] on the same throwable leaves the second one empty — which
 * would look exactly like a server that didn't send a code. Anything needing
 * more than the slug takes the object and reads what it wants from it.
 */
fun Throwable.errorJson(json: Json): JsonObject? {
    val body = (this as? HttpException)?.response()?.errorBody()?.string() ?: return null
    return runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
}

/**
 * Extract the server's stable `{"error": "<slug>"}` code from a failed response,
 * or null. The HTTP status alone can't always disambiguate (e.g. a 400 that is
 * `invalid_handle` vs `handle_unchanged`), so callers map the slug to copy.
 */
fun Throwable.errorSlug(json: Json): String? =
    errorJson(json)?.get("error")?.jsonPrimitive?.content
