package com.fabledsword.roundtable.auth

import com.fabledsword.roundtable.api.AuthApi
import com.fabledsword.roundtable.api.OidcApi
import com.fabledsword.roundtable.api.UsersApi
import com.fabledsword.roundtable.blocks.BlockRegistry
import com.fabledsword.roundtable.models.wire.AppealRequest
import com.fabledsword.roundtable.models.wire.AppealResult
import com.fabledsword.roundtable.models.wire.LoginRequest
import com.fabledsword.roundtable.models.wire.NativeExchangeRequest
import com.fabledsword.roundtable.models.wire.PasswordResetRequest
import com.fabledsword.roundtable.models.wire.RegisterRequest
import com.fabledsword.roundtable.models.wire.RegisterResult
import com.fabledsword.roundtable.models.wire.SelfUser
import com.fabledsword.roundtable.store.MessageStore
import kotlinx.serialization.json.Json
import retrofit2.Retrofit
import retrofit2.create
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Auth actions over the API + [AuthStore]. The session cookie is captured by
 * [com.fabledsword.roundtable.api.AuthCookieInterceptor]; here we persist the
 * returned user and clear it on logout.
 */
@Singleton
class AuthController @Inject constructor(
    retrofit: Retrofit,
    private val authStore: AuthStore,
    private val json: Json,
    private val store: MessageStore,
    private val blocks: BlockRegistry,
) {
    private val api: AuthApi = retrofit.create()
    private val usersApi: UsersApi = retrofit.create()
    private val oidcApi: OidcApi = retrofit.create()

    suspend fun signIn(
        email: String,
        password: String,
    ): SelfUser {
        val loginUser = api.login(LoginRequest(email = email, password = password))
        return hydrateSelf(loginUser)
    }

    /**
     * Ask to be let back in.
     *
     * Filed from the session the member already holds: a suspension confines a
     * login rather than refusing it. No password, because an SSO-only member
     * has none and must be able to appeal too.
     */
    suspend fun appeal(message: String): AppealResult = api.appeal(AppealRequest(message))

    /**
     * Ask for a password-reset link.
     *
     * Returns Unit on purpose: the server answers 200 for an address it has
     * never seen, so there is nothing here worth reporting back except that the
     * request was accepted. A caller that tried to say more than that would be
     * inventing the one fact the endpoint declines to disclose.
     */
    suspend fun requestPasswordReset(email: String) =
        api.requestPasswordReset(PasswordResetRequest(email = email))

    /**
     * Ask for another verification link.
     *
     * Unit for the same reason as [requestPasswordReset]: the server answers
     * identically for an address with no account, one already verified, and one
     * that just got a link, so there is nothing true to hand back beyond "the
     * ask went through".
     */
    suspend fun requestVerificationEmail(email: String) =
        api.resendVerification(PasswordResetRequest(email = email))

    /** Registers a new account (optionally via an invite). Register returns no
     *  session, so a verified account is signed in immediately; an unverified one
     *  ([RegisterResult.emailVerified] false) must verify by email first. */
    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        invite: String?,
    ): RegisterResult {
        val result =
            api.register(
                RegisterRequest(
                    email = email,
                    password = password,
                    displayName = displayName,
                    invite = invite,
                ),
            )
        if (result.emailVerified) signIn(email, password)
        return result
    }

    /** Completes native SSO: swaps the one-time code (proving possession of the
     *  PKCE verifier) for a session, then persists the returned user. */
    suspend fun exchangeNative(
        code: String,
        verifier: String,
    ): SelfUser {
        val exchangeUser = api.nativeExchange(NativeExchangeRequest(code = code, codeVerifier = verifier))
        return hydrateSelf(exchangeUser)
    }

    /** Completes native OIDC linking: redeems the one-time link_code (proving PKCE
     *  possession) so the server attaches the external identity to the signed-in
     *  account. No session change — the account is already signed in. */
    suspend fun linkNative(
        code: String,
        verifier: String,
    ) {
        oidcApi.linkExchange(NativeExchangeRequest(code = code, codeVerifier = verifier))
    }

    /** Persists the authoritative self view. The login/exchange response omits
     *  capabilities, so re-fetch GET /api/users/me (which includes them) and fall
     *  back to [fallback] if that follow-up call fails. */
    private suspend fun hydrateSelf(fallback: SelfUser): SelfUser {
        val user = runCatching { usersApi.me() }.getOrDefault(fallback)
        authStore.setUserJson(json.encodeToString(SelfUser.serializer(), user))
        return user
    }

    /** Re-fetches the signed-in user (e.g. on app resume) so capabilities/profile
     *  stay fresh. Returns null and leaves the stored user untouched on failure. */
    suspend fun refreshSelf(): SelfUser? {
        val user = runCatching { usersApi.me() }.getOrNull() ?: return null
        authStore.setUserJson(json.encodeToString(SelfUser.serializer(), user))
        return user
    }

    suspend fun signOut() {
        runCatching { api.logout() }
        authStore.setSessionCookie(null)
        authStore.setUserJson(null)
        // Or the next person to sign in on this device inherits a marker that
        // silently suppresses their own notifications.
        authStore.setLastNotifiedAt(null)
        // And their conversations. A cache that outlives a session is the same
        // mistake as a socket that does, with worse consequences.
        runCatching { store.clear() }
        // And their block list, which would otherwise hide, from the next member
        // on this device, people they have never met.
        blocks.clear()
    }

    fun currentUser(): SelfUser? =
        authStore.userJson.value?.let { raw ->
            runCatching { json.decodeFromString(SelfUser.serializer(), raw) }.getOrNull()
        }
}
