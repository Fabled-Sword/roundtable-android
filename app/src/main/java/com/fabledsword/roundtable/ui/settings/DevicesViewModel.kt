package com.fabledsword.roundtable.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.account.AccountRepository
import com.fabledsword.roundtable.models.wire.DeviceSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DevicesUiState(
    val loading: Boolean = true,
    val sessions: List<DeviceSession> = emptyList(),
    val loadFailed: Boolean = false,
    // The session id being ended, [ALL_OTHERS] for the bulk action, or null.
    val busy: String? = null,
    val error: String? = null,
) {
    val others: Int get() = sessions.count { !it.current }
}

internal const val ALL_OTHERS = "others"

/** Backs the Signed-in devices section: list, end one, end the rest. */
@HiltViewModel
class DevicesViewModel @Inject constructor(
    private val repository: AccountRepository,
) : ViewModel() {

    var state by mutableStateOf(DevicesUiState())
        private set

    init {
        viewModelScope.launch {
            runCatching { repository.deviceSessions() }
                .onSuccess { state = state.copy(loading = false, sessions = it) }
                .onFailure { state = state.copy(loading = false, loadFailed = true) }
        }
    }

    fun end(session: DeviceSession) {
        state = state.copy(busy = session.id, error = null)
        viewModelScope.launch {
            runCatching { repository.endSession(session.id) }
                .onSuccess { state = state.copy(busy = null, sessions = state.sessions - session) }
                .onFailure { state = state.copy(busy = null, error = "Couldn't sign that device out.") }
        }
    }

    fun endOthers() {
        state = state.copy(busy = ALL_OTHERS, error = null)
        viewModelScope.launch {
            runCatching { repository.endOtherSessions() }
                .onSuccess { state = state.copy(busy = null, sessions = state.sessions.filter { it.current }) }
                .onFailure { state = state.copy(busy = null, error = "Couldn't sign the other devices out.") }
        }
    }
}
