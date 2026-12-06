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
import com.fabledsword.roundtable.invites.InviteRepository
import com.fabledsword.roundtable.models.wire.ProviderInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import retrofit2.HttpException
import javax.inject.Inject

/**
 * Onboarding via a tapped invite link. The instance URL + invite token were
 * captured into [AuthStore] by the deep-link handler; here we validate the invite,
 * then offer both SSO ("Continue with …", carrying the invite) and email/password
 * registration — mirroring the web RegisterView.
 */
@HiltViewModel
class JoinViewModel @Inject constructor(
    private val auth: AuthController,
    private val authStore: AuthStore,
    private val configRepository: ConfigRepository,
    private val inviteRepository: InviteRepository,
    private val ssoController: SsoController,
) : ViewModel() {

    /** What the community calls itself, for the greeting at the top of the screen. */
    val siteName: StateFlow<String> = authStore.siteName

    private val inviteToken: String? = authStore.pendingInvite.value

    var loading by mutableStateOf(true)
        private set

    var inviteValid by mutableStateOf(false)
        private set

    var boundEmail by mutableStateOf<String?>(null)
        private set

    var note by mutableStateOf<String?>(null)
        private set

    var providers by mutableStateOf<List<ProviderInfo>>(emptyList())
        private set

    var email by mutableStateOf("")
        private set

    var displayName by mutableStateOf("")
        private set

    var password by mutableStateOf("")
        private set

    var submitting by mutableStateOf(false)
        private set

    var ssoInProgress by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** Registered, but the instance requires email verification before sign-in. */
    var verifyEmailNotice by mutableStateOf(false)
        private set

    var launchUrl by mutableStateOf<String?>(null)
        private set

    /** One-shot: joined (SSO or a verified register) → navigate to the feed. */
    var signedIn by mutableStateOf(false)
        private set

    init {
        load()
        viewModelScope.launch { ssoController.inProgress.collect { ssoInProgress = it } }
        viewModelScope.launch {
            ssoController.signedIn.collect {
                authStore.setPendingInvite(null)
                signedIn = true
            }
        }
        viewModelScope.launch { ssoController.failures.collect { error = it } }
    }

    fun onEmailChange(value: String) {
        if (boundEmail == null) email = value
        error = null
    }

    fun onDisplayNameChange(value: String) {
        displayName = value
        error = null
    }

    fun onPasswordChange(value: String) {
        password = value
        error = null
    }

    /** Opens the provider's OIDC flow in a Custom Tab, carrying the invite token. */
    fun startSso(provider: ProviderInfo) {
        val base = authStore.baseUrl.value
        if (base.isNullOrBlank()) {
            error = "Something went wrong. Please reopen your invite."
            return
        }
        error = null
        launchUrl = ssoController.startUrl(base, provider.slug, inviteToken)
    }

    fun onSsoLaunched() {
        launchUrl = null
    }

    fun submitRegister() {
        if (submitting || ssoInProgress) return
        val invalid = validationError()
        if (invalid != null) {
            error = invalid
            return
        }
        viewModelScope.launch {
            submitting = true
            error = null
            try {
                val result = auth.register(email.trim(), password, displayName.trim(), inviteToken)
                submitting = false
                if (result.emailVerified) {
                    authStore.setPendingInvite(null)
                    signedIn = true
                } else {
                    verifyEmailNotice = true
                }
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Throwable,
            ) {
                submitting = false
                error = mapRegisterError(e)
            }
        }
    }

    /** Abandon the invite so the app stops routing to Join. */
    fun cancel() {
        authStore.setPendingInvite(null)
    }

    private fun load() {
        viewModelScope.launch {
            val info = inviteToken?.let { runCatching { inviteRepository.validate(it) }.getOrNull() }
            inviteValid = info?.valid == true
            boundEmail = info?.email
            note = info?.note
            info?.email?.let { email = it }
            providers = runCatching { configRepository.fetch().providers }.getOrDefault(emptyList())
            loading = false
        }
    }

    private fun validationError(): String? =
        when {
            displayName.isBlank() -> "Enter your name."
            !email.contains('@') -> "Enter a valid email address."
            password.length < MIN_PASSWORD -> "Password must be at least $MIN_PASSWORD characters."
            else -> null
        }

    private fun mapRegisterError(e: Throwable): String =
        when ((e as? HttpException)?.code()) {
            HTTP_CONFLICT -> "That email or username is already taken."
            HTTP_FORBIDDEN -> "Your invite isn't valid — it may be used up or for a different email."
            HTTP_TOO_MANY -> "Too many attempts. Try again in a moment."
            else -> "Couldn't create your account. Please check your details and try again."
        }

    private companion object {
        const val MIN_PASSWORD = 12
        const val HTTP_FORBIDDEN = 403
        const val HTTP_CONFLICT = 409
        const val HTTP_TOO_MANY = 429
    }
}
