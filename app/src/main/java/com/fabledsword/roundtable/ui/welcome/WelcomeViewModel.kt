package com.fabledsword.roundtable.ui.welcome

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.models.wire.Welcome
import com.fabledsword.roundtable.welcome.WelcomeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WelcomeUiState(
    val welcome: Welcome? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * The disclosure, and whether this member is owed it.
 *
 * Two behaviours are deliberate and both are about failing in the safe
 * direction:
 *
 * A failed read leaves [WelcomeUiState.welcome] null, which shows NOTHING. A
 * blip must not raise a first-run takeover over somebody who has already read
 * it — and must not let one be dismissed on the strength of a screen that never
 * rendered.
 *
 * The ack is optimistic so dismissing feels immediate; if the call fails the
 * screen returns on the next read, which is the direction worth failing in.
 */
@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val repository: WelcomeRepository,
) : ViewModel() {

    var state by mutableStateOf(WelcomeUiState())
        private set

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.read() }
                .onSuccess { state = WelcomeUiState(welcome = it, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    /** Record that this member has seen it. Safe to call when they have not been
     *  shown anything — the server never moves the stored version backwards. */
    fun acknowledge() {
        val seen = state.welcome ?: return
        state = state.copy(welcome = seen.copy(needsAck = false))
        viewModelScope.launch { runCatching { repository.ack() } }
    }

    private companion object {
        const val LOAD_ERROR = "Couldn't load this. Try again."
    }
}
