package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A handle-change request. Changing a handle is a request → admin-approval
 * workflow (the handle does NOT change until approved), so this is the pending
 * (or last-decided) request, not the live handle. Mirrors the server's
 * HandleChangeRequest.to_dict().
 */
@Serializable
data class HandleRequest(
    val id: String,
    @SerialName("requested_handle") val requestedHandle: String,
    // pending | approved | rejected | cancelled
    val status: String,
    val note: String? = null,
    // Admin's reason, present on a rejection.
    @SerialName("decision_note") val decisionNote: String? = null,
    @SerialName("decided_at") val decidedAt: String? = null,
    @SerialName("created_at") val createdAt: String,
)

/** GET /api/users/me/handle-request wraps the (nullable) pending request. */
@Serializable
data class HandleRequestEnvelope(val request: HandleRequest? = null)

/** POST /api/users/me/handle-request body. [note] is omitted when null. */
@Serializable
data class HandleRequestInput(val handle: String, val note: String? = null)

/**
 * One external (OIDC) identity linked to the signed-in account. Identified for
 * unlink by its [provider] slug. [available] is false when the provider was
 * removed from the site registry (the link can still be unlinked).
 */
@Serializable
data class LinkedIdentity(
    val provider: String,
    val label: String,
    val available: Boolean = true,
    @SerialName("linked_at") val linkedAt: String,
)

/** GET /api/auth/oidc/links: the account's links + whether it also has a
 *  password. [hasPassword] gates unlinking the last remaining login method. */
@Serializable
data class OidcLinks(
    val items: List<LinkedIdentity> = emptyList(),
    @SerialName("has_password") val hasPassword: Boolean = false,
)

/** One signed-in device, as GET /api/auth/sessions lists it. */
@Serializable
data class DeviceSession(
    val id: String,
    // A short name the server derives from the User-Agent ("Roundtable for Android").
    val device: String,
    @SerialName("created_at") val createdAt: String,
    // Moved forward every few minutes, not on every request.
    @SerialName("last_seen_at") val lastSeenAt: String,
    val current: Boolean = false,
)

@Serializable
data class DeviceSessions(val sessions: List<DeviceSession> = emptyList())
