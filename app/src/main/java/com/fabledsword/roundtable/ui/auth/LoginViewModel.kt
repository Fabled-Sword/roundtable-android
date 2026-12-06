package com.fabledsword.roundtable.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.SsoController
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.models.wire.ProviderInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthController,
    private val authStore: AuthStore,
    private val configRepository: ConfigRepository,
    private val ssoController: SsoController,
) : ViewModel() {

    /** What the community calls itself, for the greeting at the top of the screen. */
    val siteName: StateFlow<String> = authStore.siteName

    var email by mutableStateOf("")
        private set

    var password by mutableStateOf("")
        private set

    var submitting by mutableStateOf(false)
        private set

    /** SSO round-trip in flight (Custom Tab open or exchange running). */
    var ssoInProgress by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /**
     * Sign-in was refused because the email is unconfirmed.
     *
     * Held apart from [error] because it changes what the screen can OFFER, not
     * just what it says: this is the one refusal the member can act on from
     * here, by asking for another link.
     */
    var unverified by mutableStateOf(false)
        private set

    /**
     * The session that just opened is a confined one.
     *
     * A suspension does not refuse the login — it confines it — so a
     * SUCCESSFUL sign-in can still mean "not the app". The screen reads this
     * alongside [signedIn] to decide where to send them.
     */
    var signedInSuspended by mutableStateOf(false)
        private set

    /** Enabled external-login providers from `/api/config` (empty = password only). */
    var providers by mutableStateOf<List<ProviderInfo>>(emptyList())
        private set

    /** One-shot: the SSO start URL to open in a Custom Tab. Screen consumes it, then calls [onSsoLaunched]. */
    var launchUrl by mutableStateOf<String?>(null)
        private set

    /** One-shot: sign-in succeeded (password or SSO) → navigate away. */
    var signedIn by mutableStateOf(false)
        private set

    init {
        loadProviders()
        viewModelScope.launch { ssoController.inProgress.collect { ssoInProgress = it } }
        viewModelScope.launch {
            ssoController.signedIn.collect {
                // The exchange hydrates /me, so the stored user already knows.
                signedInSuspended = auth.currentUser()?.suspension != null
                signedIn = true
            }
        }
        viewModelScope.launch { ssoController.failures.collect { error = it } }
    }

    fun onEmailChange(value: String) {
        email = value
        error = null
        unverified = false
    }

    fun onPasswordChange(value: String) {
        password = value
        error = null
    }

    fun submit() {
        if (email.isBlank() || password.isBlank() || submitting) return
        viewModelScope.launch {
            submitting = true
            error = null
            unverified = false
            try {
                val user = auth.signIn(email.trim(), password)
                submitting = false
                signedInSuspended = user.suspension != null
                signedIn = true
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Throwable,
            ) {
                submitting = false
                error = mapError(e)
                unverified = (e as? HttpException)?.code() == HTTP_FORBIDDEN
            }
        }
    }

    /** Opens the provider's OIDC flow in a Custom Tab (no invite — a plain sign-in). */
    fun startSso(provider: ProviderInfo) {
        val base = authStore.baseUrl.value
        if (base.isNullOrBlank()) {
            error = "Set your server address first."
            return
        }
        error = null
        launchUrl = ssoController.startUrl(base, provider.slug, invite = null)
    }

    fun onSsoLaunched() {
        launchUrl = null
    }

    private fun loadProviders() {
        viewModelScope.launch {
            // Best-effort: a config-fetch failure just hides the SSO buttons; password
            // sign-in still works, so no error is surfaced.
            providers = runCatching { configRepository.fetch().providers }.getOrDefault(emptyList())
        }
    }

    private fun mapError(e: Throwable): String =
        when ((e as? HttpException)?.code()) {
            HTTP_UNAUTHORIZED -> "Wrong email or password."
            // The only meaning 403 has here: a suspension signs in and is
            // confined, so it never arrives as this code.
            HTTP_FORBIDDEN -> "Confirm your email before signing in."
            HTTP_TOO_MANY -> "Too many attempts. Try again in a moment."
            else -> "Couldn't sign in. Check the server address and try again."
        }

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        const val HTTP_TOO_MANY = 429
    }
}
