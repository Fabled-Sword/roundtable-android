package com.fabledsword.roundtable.ui.auth

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.util.rateLimitWait
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** What the reset prompt knows while it is open. [sent] is terminal: once the
 *  request is away the dialog only has the neutral confirmation left to show. */
data class PasswordResetUiState(
    val email: String = "",
    val busy: Boolean = false,
    val sent: Boolean = false,
    val error: String? = null,
)

/**
 * Asking for a password-reset link, from the phone.
 *
 * Its own model rather than more surface on [LoginViewModel] — that one owns
 * getting IN with a credential you have, this owns the case where you haven't
 * got one, and it forgets everything the moment the prompt closes.
 *
 * **The success state is deliberately not a claim.** The server answers 200 for
 * an address it has never seen, so that it cannot be used to ask who is a
 * member. A client that said "sent!" would hand back exactly the fact the
 * server refused to give — so the copy says *if* there is an account, and the
 * only thing this model actually knows is that the request was accepted.
 */
@HiltViewModel
class PasswordResetViewModel @Inject constructor(
    private val auth: AuthController,
    private val json: Json,
) : ViewModel() {

    var state by mutableStateOf(PasswordResetUiState())
        private set

    /** Opened fresh each time, seeded with whatever was typed on the sign-in
     *  form — the address they were already trying is nearly always the one. */
    fun open(email: String) {
        state = PasswordResetUiState(email = email)
    }

    fun onEmailChange(value: String) {
        state = state.copy(email = value, error = null)
    }

    fun send() {
        val email = state.email.trim()
        if (email.isBlank() || state.busy || state.sent) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { auth.requestPasswordReset(email) }
                .onSuccess { state = state.copy(busy = false, sent = true) }
                .onFailure { state = state.copy(busy = false, error = messageFor(it)) }
        }
    }

    /**
     * Every reset request sends mail, so the server meters them. A refusal is
     * not a failure to retry into; it is a wait, and it says how long.
     */
    private fun messageFor(e: Throwable): String =
        e.rateLimitWait(json)?.let { wait -> "Too many reset requests. $wait" }
            ?: "Couldn't reach the server. Check the address and try again."
}
