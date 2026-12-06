package com.fabledsword.roundtable.models.wire

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
)

/** POST /api/auth/password-reset/request. Just the address — the server decides
 *  whether an account exists behind it and never says which way it went. */
@Serializable
data class PasswordResetRequest(
    val email: String,
)

@Serializable
data class NativeExchangeRequest(
    val code: String,
    @SerialName("code_verifier") val codeVerifier: String,
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    @SerialName("display_name") val displayName: String,
    // Absent handle → server derives it from the display name.
    val invite: String? = null,
)

@Serializable
data class RegisterResult(
    val id: String,
    val email: String? = null,
    @SerialName("display_name") val displayName: String = "",
    // false when the instance has SMTP configured → user must verify before signing in.
    @SerialName("email_verified") val emailVerified: Boolean = false,
)

@Serializable
data class InviteInfo(
    val valid: Boolean = false,
    val email: String? = null,
    val note: String? = null,
)

@Serializable
data class ClientVersion(
    val version: String,
    @SerialName("apk_url") val apkUrl: String = "/api/client/apk",
    // What the DECISION runs on: minutes-since-2020 stamped at build time, so
    // it rises across every branch and lane. Null from a server whose sidecar
    // predates it, which sends the app back to comparing names.
    @SerialName("version_code") val versionCode: Int? = null,
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    // The APK's SHA-256, checked against the download before it is installed.
    // Null from a server whose sidecar predates it; the download is then trusted
    // as before, and Android's own signature check still stands behind it.
    val sha256: String? = null,
)

@Serializable
data class SelfUser(
    val id: String,
    val email: String? = null,
    @SerialName("display_name") val displayName: String = "",
    val handle: String = "",
    @SerialName("avatar_path") val avatarPath: String? = null,
    val bio: String? = null,
    @SerialName("status_text") val statusText: String? = null,
    @SerialName("email_digest_enabled") val emailDigestEnabled: Boolean = false,
    @SerialName("web_push_enabled") val webPushEnabled: Boolean = false,
    @SerialName("is_admin") val isAdmin: Boolean = false,
    // Effective delegated capabilities. Absent from the login/exchange response
    // (defaults empty); populated by GET /api/users/me. See [Capabilities].
    val capabilities: List<String> = emptyList(),
    // Null for almost everybody. When set, this member is signed in and
    // confined — see [SelfSuspension] and the Suspended destination.
    val suspension: SelfSuspension? = null,
)

@Serializable
data class ProviderInfo(
    val slug: String,
    val label: String,
)

@Serializable
data class PublicConfig(
    @SerialName("registration_mode") val registrationMode: String = "invite",
    val bootstrap: Boolean = false,
    val providers: List<ProviderInfo> = emptyList(),
    // What this community calls itself. NOT NULL server-side; the default here
    // only covers a config that has not arrived yet.
    @SerialName("site_name") val siteName: String = "Roundtable",
    @SerialName("brand_accent") val brandAccent: String? = null,
    @SerialName("brand_secondary") val brandSecondary: String? = null,
    @SerialName("members_can_invite") val membersCanInvite: Boolean = true,
    // off | open | approval. Public so the client can HIDE the create
    // affordance rather than offer a button that 403s — the server says as
    // much where it serves this. Defaults to the safe end: if the config
    // hasn't loaded, don't offer a create that might not be allowed.
    @SerialName("group_creation") val groupCreation: String = "approval",
    // Voice (P5): whether calls are enabled, the admin STUN servers to seed ICE,
    // and whether ephemeral TURN relay creds are available (fetch per join).
    @SerialName("voice_enabled") val voiceEnabled: Boolean = false,
    // Already ANDed with voiceEnabled by the server — a camera button on a
    // call that cannot happen is a button that lies.
    @SerialName("video_enabled") val videoEnabled: Boolean = false,
    @SerialName("ice_servers") val iceServers: List<IceServer> = emptyList(),
    @SerialName("voice_turn_available") val voiceTurnAvailable: Boolean = false,
    // The gold star: off until the site owner turns it on. Off hides the star
    // slot, the 🌟 chip and the star tracks.
    @SerialName("gold_stars_enabled") val goldStarsEnabled: Boolean = false,
)
