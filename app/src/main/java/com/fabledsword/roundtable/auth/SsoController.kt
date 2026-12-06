package com.fabledsword.roundtable.auth

import android.net.Uri
import com.fabledsword.roundtable.di.ApplicationScope
import com.fabledsword.roundtable.util.Pkce
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Drives the native SSO handoff for any screen (Login, Join). It is the SINGLE
 * collector of [SsoRedirectBus], so a `roundtable://auth` redirect is exchanged
 * exactly once — with the PKCE verifier this controller stashed. Screens observe
 * [inProgress] (button/spinner state), the one-shot [signedIn] (navigate away),
 * and the one-shot [failures] (error copy). App-scoped so an in-flight exchange
 * survives the screen being recreated behind the Custom Tab.
 */
@Singleton
class SsoController @Inject constructor(
    private val auth: AuthController,
    ssoRedirectBus: SsoRedirectBus,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val inProgressFlow = MutableStateFlow(false)
    val inProgress: StateFlow<Boolean> = inProgressFlow.asStateFlow()

    private val signedInFlow = oneShot<Unit>()
    val signedIn: SharedFlow<Unit> = signedInFlow.asSharedFlow()

    private val failuresFlow = oneShot<String>()
    val failures: SharedFlow<String> = failuresFlow.asSharedFlow()

    // Native OIDC linking (from the profile screen) reuses this controller — it's
    // the single collector of the redirect bus and owns the PKCE verifier.
    private val linkOutcomeFlow = oneShot<LinkOutcome>()
    val linkOutcome: SharedFlow<LinkOutcome> = linkOutcomeFlow.asSharedFlow()

    private var pendingVerifier: String? = null

    init {
        scope.launch { ssoRedirectBus.results.collect(::onRedirect) }
    }

    /**
     * Generates + stashes a PKCE verifier and returns the provider's start URL for a
     * Custom Tab. [invite] (present when the flow began from an invite) rides along
     * so the server can provision an invited user straight through SSO.
     */
    fun startUrl(
        baseUrl: String,
        slug: String,
        invite: String?,
    ): String {
        val verifier = Pkce.newVerifier()
        pendingVerifier = verifier
        inProgressFlow.value = true
        val inviteParam = if (invite.isNullOrBlank()) "" else "&invite=${Uri.encode(invite)}"
        val base = baseUrl.trimEnd('/')
        return "$base/api/auth/oidc/$slug/start?native=1&nsc=${Pkce.challenge(verifier)}$inviteParam"
    }

    /**
     * Native link start: a signed-in member connecting [slug] to their account. Like
     * [startUrl] but with `link=1` — the callback hands back a `link_code` (not a
     * login code) that [linkOutcome] resolves via `/native/link-exchange`.
     */
    fun linkStartUrl(
        baseUrl: String,
        slug: String,
    ): String {
        val verifier = Pkce.newVerifier()
        pendingVerifier = verifier
        inProgressFlow.value = true
        val base = baseUrl.trimEnd('/')
        return "$base/api/auth/oidc/$slug/start?link=1&native=1&nsc=${Pkce.challenge(verifier)}"
    }

    private fun onRedirect(result: SsoRedirectResult) {
        when (result) {
            is SsoRedirectResult.Code -> exchange(result.value)
            is SsoRedirectResult.Error -> {
                inProgressFlow.value = false
                failuresFlow.tryEmit(mapSsoError(result.code))
            }
            is SsoRedirectResult.LinkCode -> exchangeLink(result.value)
            is SsoRedirectResult.LinkError -> {
                inProgressFlow.value = false
                linkOutcomeFlow.tryEmit(LinkOutcome.Error(mapLinkError(result.code)))
            }
        }
    }

    private fun exchange(code: String) {
        val verifier = pendingVerifier
        if (verifier == null) {
            inProgressFlow.value = false
            failuresFlow.tryEmit("Sign-in expired. Please try again.")
            return
        }
        scope.launch {
            try {
                auth.exchangeNative(code, verifier)
                pendingVerifier = null
                inProgressFlow.value = false
                signedInFlow.tryEmit(Unit)
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Throwable,
            ) {
                inProgressFlow.value = false
                val suspended = (e as? HttpException)?.code() == HTTP_FORBIDDEN
                failuresFlow.tryEmit(
                    if (suspended) "Your account is suspended." else "Couldn't complete sign-in. Please try again.",
                )
            }
        }
    }

    private fun mapSsoError(code: String): String =
        when (code) {
            "invite_required" -> "You need an invite to join this community."
            "invite_email_mismatch" -> "This invite is for a different email address."
            "registration_closed" -> "This community isn't accepting new members."
            "email_not_verified" -> "Verify your email with your provider, then try again."
            "account_suspended" -> "Your account is suspended."
            "provider_not_configured" -> "That sign-in option isn't available right now."
            else -> "Sign-in was cancelled or failed. Please try again."
        }

    private fun exchangeLink(code: String) {
        val verifier = pendingVerifier
        if (verifier == null) {
            inProgressFlow.value = false
            linkOutcomeFlow.tryEmit(LinkOutcome.Error("Linking expired. Please try again."))
            return
        }
        scope.launch {
            try {
                auth.linkNative(code, verifier)
                pendingVerifier = null
                inProgressFlow.value = false
                linkOutcomeFlow.tryEmit(LinkOutcome.Success)
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Throwable,
            ) {
                inProgressFlow.value = false
                linkOutcomeFlow.tryEmit(LinkOutcome.Error(mapLinkException(e)))
            }
        }
    }

    private fun mapLinkError(code: String): String =
        when (code) {
            "already_linked_elsewhere" -> ALREADY_LINKED
            else -> LINK_FAILED
        }

    private fun mapLinkException(e: Throwable): String =
        if ((e as? HttpException)?.code() == HTTP_CONFLICT) ALREADY_LINKED else LINK_FAILED

    private companion object {
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
        const val ALREADY_LINKED = "That account is already connected to a different member."
        const val LINK_FAILED = "Couldn't connect that account. Please try again."

        fun <T> oneShot(): MutableSharedFlow<T> =
            MutableSharedFlow(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }
}

/** Outcome of a native OIDC link attempt, surfaced to the profile screen. */
sealed interface LinkOutcome {
    data object Success : LinkOutcome

    data class Error(val message: String) : LinkOutcome
}
