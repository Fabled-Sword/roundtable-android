package com.fabledsword.roundtable.promotions

/*
 * Reading a comma-separated tag field while somebody is still typing in it.
 *
 * Fiddly enough to be worth its own tested rules rather than three expressions
 * buried in a view model: the field holds finished tags AND the fragment being
 * typed, and every one of the three questions below is asked of that same
 * string at a different moment.
 *
 * The web asks the same questions inline in PromoteDialog.vue. If that ever
 * grows a bug, this is the shape to move it to.
 *
 * Comma is the delimiter and spaces are NOT one: the server's `normalize_tag`
 * collapses internal whitespace but keeps it, so "board games" is one tag and
 * splitting on spaces would silently make it two.
 */

/**
 * The fragment being typed — the part after the last comma.
 *
 * This is what gets autocompleted. Empty when the field ends in a comma, which
 * is the moment just after a tag was accepted and before the next is begun:
 * suggesting anything there would be guessing at a word with no letters in it.
 */
fun typingFragment(raw: String): String = raw.substringAfterLast(',').trim()

/**
 * The tags already settled — everything before the last comma.
 *
 * Lowercased to match what the server stores, because these are compared
 * against suggestions to drop the ones already chosen, and a member who typed
 * `Music` should not be offered `music`.
 */
fun chosenTags(raw: String): List<String> =
    raw.split(',')
        .dropLast(1)
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }

/**
 * The field after accepting [label], ready for the next tag.
 *
 * Replaces the fragment being typed rather than appending, since that fragment
 * is a partial spelling of the thing just chosen. Ends with ", " so typing can
 * continue without the member having to reach for a comma — which is the
 * keystroke they would otherwise have to know about.
 */
fun applyTagSuggestion(raw: String, label: String): String {
    val settled = raw.split(',').dropLast(1).map { it.trim() }.filter { it.isNotEmpty() }
    return (settled + label).joinToString(", ") + ", "
}
