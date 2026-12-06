package com.fabledsword.roundtable.ui.photos

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Why an add was refused, in words.
 *
 * Pure and apart from the view model because these refusals are the feature's
 * whole surface — a tag that can't happen has to explain itself well enough
 * that nobody tries again, especially the permanent one.
 *
 * Note what is deliberately NOT said: `cannot_add` covers both "no such person"
 * and "they can't see this photo", and this copy keeps them together. Told
 * apart, the endpoint would answer membership questions about private rooms one
 * name at a time, and copy that helpfully distinguishes them undoes what the
 * API withholds.
 *
 * Mirrors the web's `utils/photoPeople.addPersonMessage`.
 */
fun addPersonMessage(body: JsonObject?): String {
    val code = body?.get("error")?.jsonPrimitive?.content
    return when (code) {
        // The one refusal that is permanent, so it says which kind it is: "they
        // took themselves out" and "someone took them out" call for different
        // things next — an apology, or a word with the photo's owner.
        REMOVED_FROM_PHOTO ->
            if (body["self_removed"]?.jsonPrimitive?.booleanOrNull == true) {
                "They took themselves out of this photo, so they can't be added back."
            } else {
                "They were removed from this photo, so they can't be added back."
            }
        ALREADY_ADDED -> "They're already in this photo."
        CANNOT_ADD -> "They can't be added to this photo."
        else -> "Couldn't add them. Try again."
    }
}

/** The warning before a removal, which is permanent either way.
 *
 *  Both forms have to make clear that nobody can put the name back — including
 *  whoever is tapping, who might reasonably assume they can undo a mistake.
 *  That asymmetry is the entire consent model, so it is stated, not implied. */
fun removalWarning(self: Boolean): String =
    if (self) {
        "You won't be able to be added back to this photo — not by anyone."
    } else {
        "They won't be able to be added back to this photo — not by anyone, including you."
    }

private const val REMOVED_FROM_PHOTO = "removed_from_photo"
private const val ALREADY_ADDED = "already_added"
private const val CANNOT_ADD = "cannot_add"
