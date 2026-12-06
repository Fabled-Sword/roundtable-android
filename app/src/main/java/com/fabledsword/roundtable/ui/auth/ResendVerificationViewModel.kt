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

/** [sent] is terminal — once the ask is away there is only the neutral
 *  confirmation left, because the server said nothing more than "received". */
data class ResendUiState(
    val busy: Boolean = false,
    val sent: Boolean = false,
    val error: String? = null,
)

/**
 * Asking for another verification link.
 *
 * Sibling to [PasswordResetViewModel] and deliberately not merged with it: the
 * two endpoints share a shape — an address anybody can type, one answer for
 * every case, a metered budget — but they are reached from different places by
 * people in different trouble, and the copy is the part that has to differ. The
 * duplication that mattered, rendering the wait, is shared instead.
 */
@HiltViewModel
class ResendVerificationViewModel @Inject constructor(
    private val auth: AuthController,
    private val json: Json,
) : ViewModel() {

    var state by mutableStateOf(ResendUiState())
        private set

    fun send(email: String) {
        val address = email.trim()
        if (address.isBlank() || state.busy || state.sent) return
        state = state.copy(busy = true, error = null)
        viewModelScope.launch {
            runCatching { auth.requestVerificationEmail(address) }
                .onSuccess { state = state.copy(busy = false, sent = true) }
                .onFailure { state = state.copy(busy = false, error = messageFor(it)) }
        }
    }

    private fun messageFor(e: Throwable): String =
        e.rateLimitWait(json)?.let { wait -> "Too many requests. $wait" }
            ?: "Couldn't reach the server. Try again shortly."
}
