package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** PATCH /api/users/me body for the PROFILE — what other people see of you.
 *  All three are always sent (the form holds them all), so clearing bio/status
 *  = sending an empty string. */
@Serializable
data class ProfileUpdate(
    @SerialName("display_name") val displayName: String,
    val bio: String,
    @SerialName("status_text") val statusText: String,
)

/**
 * PATCH /api/users/me body for the notification preferences this app owns.
 *
 * The same route, a different body, because these are a different thing:
 * neither is identity, and a profile save should not be writing them.
 * The server updates only the keys it is given, so this touches exactly
 * what is here and leaves the name and bio alone.
 *
 * The digest is the whole list on purpose. It carried `web_push_enabled` while
 * the phone showed a browser-push row; that row is gone (a browser setting on a
 * phone reads as being about the phone), and sending the key anyway would write
 * back whatever value this device cached — clobbering a change made in a
 * browser since.
 */
@Serializable
data class NotificationPrefs(
    @SerialName("email_digest_enabled") val emailDigestEnabled: Boolean,
)
