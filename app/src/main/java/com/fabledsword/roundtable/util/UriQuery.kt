package com.fabledsword.roundtable.util

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Decodes a raw URL query ("a=1&b=2") into a map, URL-decoding each value. Pairs
 *  without a key are dropped; a missing value becomes "". Used by the custom-scheme
 *  deep-link parsers (SSO redirect + invite link). */
fun queryParams(rawQuery: String?): Map<String, String> {
    if (rawQuery.isNullOrEmpty()) return emptyMap()
    return rawQuery.split('&')
        .map { it.substringBefore('=') to it.substringAfter('=', "") }
        .filter { it.first.isNotEmpty() }
        .associate { (key, value) -> key to URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }
}
