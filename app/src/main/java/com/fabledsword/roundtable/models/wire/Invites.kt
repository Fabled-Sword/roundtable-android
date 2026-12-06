package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An invite link the viewer created. [status] is active | used | expired |
 * revoked; [url] is the shareable link. [createdByName] is only present for
 * admins viewing others' invites.
 */
@Serializable
data class Invite(
    val id: String,
    val token: String = "",
    val url: String = "",
    val email: String? = null,
    val note: String? = null,
    @SerialName("max_uses") val maxUses: Int = 1,
    val uses: Int = 0,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("revoked_at") val revokedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    val status: String = "active",
    @SerialName("created_by_name") val createdByName: String? = null,
)

/** A page of the viewer's invites (admins also see others'). */
@Serializable
data class InvitesPage(
    val items: List<Invite> = emptyList(),
)

/**
 * New-invite request. All fields optional: an [email] emails the link + binds it;
 * [maxUses] defaults to 1 server-side; [expiresInDays] null = never expires. The
 * JSON encoder omits nulls, so unset fields fall back to the server defaults.
 */
@Serializable
data class CreateInvite(
    val email: String? = null,
    val note: String? = null,
    @SerialName("max_uses") val maxUses: Int? = null,
    @SerialName("expires_in_days") val expiresInDays: Int? = null,
)
