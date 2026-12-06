package com.fabledsword.roundtable.util

/**
 * True if [remote] is a newer app version than [local], comparing versionNames.
 *
 * The FALLBACK path. UpdateRepository decides on versionCode whenever the server
 * sends one, because an integer stamped at build time is a real ordering key and
 * a name formatted for people is not. This is here for a server whose version
 * sidecar predates that field.
 *
 * A versionName is `YYYY.MM.DD.<minute>` — dot-separated numbers compared
 * segment by segment, missing segments treated as 0. A wholly non-numeric
 * version (a debug "dev" build) reads as all zeroes and loses to anything; the
 * DEBUG gate in the update repository is what actually suppresses prompts there.
 */
fun isNewerVersion(
    remote: String,
    local: String,
): Boolean {
    val remoteParts = versionParts(remote)
    val localParts = versionParts(local)
    val count = maxOf(remoteParts.size, localParts.size)
    for (i in 0 until count) {
        val r = remoteParts.getOrElse(i) { 0 }
        val l = localParts.getOrElse(i) { 0 }
        if (r != l) return r > l
    }
    return false
}

/**
 * The leading integer of each dot-segment, so an unrecognised suffix costs that
 * segment's precision and nothing more.
 *
 * A segment that is not a pure integer reads as its leading digits, never as
 * "unreadable": refusing it would disable updates completely, and silently,
 * because "no update available" and "cannot read this version" render
 * identically.
 *
 * The decision runs on versionCode (see UpdateRepository), so this is the
 * fallback rather than the mechanism.
 * It degrades on purpose: whatever a future format does to the tail, the parts
 * it CAN read still order correctly.
 */
private fun versionParts(version: String): List<Int> =
    version.split('.').map { segment ->
        segment.takeWhile(Char::isDigit).toIntOrNull() ?: 0
    }
