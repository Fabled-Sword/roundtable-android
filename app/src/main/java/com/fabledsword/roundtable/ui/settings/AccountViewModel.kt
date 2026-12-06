package com.fabledsword.roundtable.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.account.AccountRepository
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.auth.AuthStore
import com.fabledsword.roundtable.auth.LinkOutcome
import com.fabledsword.roundtable.auth.SsoController
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.models.wire.HandleRequest
import com.fabledsword.roundtable.models.wire.LinkedIdentity
import com.fabledsword.roundtable.models.wire.ProviderInfo
import com.fabledsword.roundtable.util.Handles
import com.fabledsword.roundtable.util.errorSlug
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

data class AccountUiState(
    // Handle-change request
    val pendingHandle: HandleRequest? = null,
    val handleField: String = "",
    val noteField: String = "",
    val submittingHandle: Boolean = false,
    val handleError: String? = null,
    // Linked OIDC identities
    val linksLoading: Boolean = true,
    val links: List<LinkedIdentity> = emptyList(),
    val hasPassword: Boolean = false,
    val linksLoadFailed: Boolean = false,
    val linksError: String? = null, // an unlink/link action error, shown under the list
    // Linking a new provider
    val allProviders: List<ProviderInfo> = emptyList(),
    val launchLinkUrl: String? = null, // one-shot: the Custom Tab URL for a link start
    val linking: Boolean = false,
)

/** Backs the account-management sections of the profile screen: the handle-change
 *  request (request → admin approval) and connected OIDC identities (list, unlink,
 *  and connect a new provider). Both sections share this instance, resolved once at
 *  the profile destination. */
@HiltViewModel
class AccountViewModel @Inject constructor(
    private val repository: AccountRepository,
    private val ssoController: SsoController,
    private val config: ConfigRepository,
    private val json: Json,
    authStore: AuthStore,
    auth: AuthController,
) : ViewModel() {

    val currentHandle: String = auth.currentUser()?.handle.orEmpty()
    private val baseUrl: String? = authStore.baseUrl.value

    var state by mutableStateOf(AccountUiState())
        private set

    val canSubmitHandle: Boolean
        get() = Handles.isValid(state.handleField) &&
            state.handleField != currentHandle &&
            !state.submittingHandle

    val canUnlink: Boolean
        get() = state.hasPassword || state.links.size > 1

    /** Providers not already linked — the candidates for a new connection. */
    val connectableProviders: List<ProviderInfo>
        get() = state.allProviders.filterNot { p -> state.links.any { it.provider == p.slug } }

    init {
        loadHandle()
        loadLinks()
        loadProviders()
        viewModelScope.launch {
            ssoController.linkOutcome.collect { outcome ->
                when (outcome) {
                    is LinkOutcome.Success -> {
                        state = state.copy(linksError = null)
                        loadLinks()
                    }
                    is LinkOutcome.Error -> state = state.copy(linksError = outcome.message)
                }
            }
        }
        viewModelScope.launch { ssoController.inProgress.collect { state = state.copy(linking = it) } }
    }

    fun onHandleChange(value: String) {
        state = state.copy(handleField = Handles.slugify(value), handleError = null)
    }

    fun onNoteChange(value: String) {
        state = state.copy(noteField = value)
    }

    fun submitHandle() {
        if (!canSubmitHandle) return
        viewModelScope.launch {
            state = state.copy(submittingHandle = true, handleError = null)
            runCatching { repository.requestHandle(state.handleField, state.noteField.trim().ifBlank { null }) }
                .onSuccess { req ->
                    state = state.copy(submittingHandle = false, pendingHandle = req, handleField = "", noteField = "")
                }
                .onFailure { e -> state = state.copy(submittingHandle = false, handleError = handleErrorCopy(e)) }
        }
    }

    fun cancelHandle() {
        viewModelScope.launch {
            runCatching { repository.cancelHandleRequest() }
                .onSuccess { state = state.copy(pendingHandle = null) }
                .onFailure { state = state.copy(handleError = GENERIC_ERROR) }
        }
    }

    fun unlink(slug: String) {
        viewModelScope.launch {
            state = state.copy(linksError = null)
            runCatching { repository.unlinkOidc(slug) }
                .onSuccess { state = state.copy(links = state.links.filterNot { it.provider == slug }) }
                .onFailure { e ->
                    val lastMethod = e.errorSlug(json) == "last_login_method"
                    state = state.copy(linksError = if (lastMethod) LAST_METHOD_ERROR else GENERIC_ERROR)
                }
        }
    }

    /** Begin connecting [slug]: hands the screen a Custom Tab URL. The result comes
     *  back via [SsoController.linkOutcome] (collected above). */
    fun startLink(slug: String) {
        val base = baseUrl
        if (base.isNullOrBlank()) {
            state = state.copy(linksError = GENERIC_ERROR)
            return
        }
        state = state.copy(linksError = null, launchLinkUrl = ssoController.linkStartUrl(base, slug))
    }

    fun onLinkLaunched() {
        state = state.copy(launchLinkUrl = null)
    }

    private fun loadProviders() {
        viewModelScope.launch {
            runCatching { config.fetch().providers }
                .onSuccess { state = state.copy(allProviders = it) }
        }
    }

    private fun loadHandle() {
        viewModelScope.launch {
            runCatching { repository.pendingHandleRequest() }
                .onSuccess { state = state.copy(pendingHandle = it) }
        }
    }

    private fun loadLinks() {
        viewModelScope.launch {
            runCatching { repository.oidcLinks() }
                .onSuccess { state = state.copy(linksLoading = false, links = it.items, hasPassword = it.hasPassword) }
                .onFailure { state = state.copy(linksLoading = false, linksLoadFailed = true) }
        }
    }

    private fun handleErrorCopy(e: Throwable): String =
        when (e.errorSlug(json)) {
            "handle_taken" -> "That handle is already taken."
            "invalid_handle" -> "2–20 characters: letters, numbers, - or _."
            "handle_unchanged" -> "That's already your handle."
            else -> GENERIC_ERROR
        }

    private companion object {
        const val GENERIC_ERROR = "Something went wrong. Try again."
        const val LAST_METHOD_ERROR = "Set a password first — this is your only way to sign in."
    }
}
