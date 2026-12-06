package com.fabledsword.roundtable.ui.invites

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabledsword.roundtable.auth.AuthController
import com.fabledsword.roundtable.config.ConfigRepository
import com.fabledsword.roundtable.invites.InvitesRepository
import com.fabledsword.roundtable.models.wire.CreateInvite
import com.fabledsword.roundtable.models.wire.Invite
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Create form fields (numbers kept as text for editing; parsed on submit). */
data class InviteDraft(
    val email: String = "",
    val note: String = "",
    val maxUses: String = "1",
    val expiresInDays: String = "",
)

data class InvitesUiState(
    val checked: Boolean = false, // access resolved (config + admin)
    val canInvite: Boolean = false,
    val invites: List<Invite> = emptyList(),
    val loading: Boolean = true,
    val creating: Boolean = false,
    val error: String? = null,
)

/** Manage invite links: gated on admin OR the members-can-invite site setting.
 *  Create a link, list your invites (admins see everyone's), and revoke. */
@HiltViewModel
class InvitesViewModel @Inject constructor(
    private val repository: InvitesRepository,
    private val config: ConfigRepository,
    auth: AuthController,
) : ViewModel() {

    private val isAdmin: Boolean = auth.currentUser()?.isAdmin == true

    var state by mutableStateOf(InvitesUiState())
        private set
    var draft by mutableStateOf(InviteDraft())
        private set

    init {
        resolveAccess()
    }

    fun updateDraft(block: (InviteDraft) -> InviteDraft) {
        draft = block(draft)
    }

    private fun resolveAccess() {
        viewModelScope.launch {
            val allowed = isAdmin || runCatching { config.fetch().membersCanInvite }.getOrDefault(false)
            state = state.copy(checked = true, canInvite = allowed, loading = allowed)
            if (allowed) reload()
        }
    }

    fun reload() {
        viewModelScope.launch {
            state = state.copy(loading = true, error = null)
            runCatching { repository.list() }
                .onSuccess { state = state.copy(invites = it, loading = false) }
                .onFailure { state = state.copy(loading = false, error = LOAD_ERROR) }
        }
    }

    fun create() {
        if (state.creating) return
        state = state.copy(creating = true, error = null)
        viewModelScope.launch {
            runCatching { repository.create(draft.toInput()) }
                .onSuccess { invite ->
                    draft = InviteDraft()
                    state = state.copy(creating = false, invites = listOf(invite) + state.invites)
                }
                .onFailure { state = state.copy(creating = false, error = CREATE_ERROR) }
        }
    }

    fun revoke(id: String) {
        viewModelScope.launch {
            runCatching { repository.revoke(id) }
                .onSuccess { updated ->
                    state = state.copy(invites = state.invites.map { if (it.id == id) updated else it })
                }
                .onFailure { state = state.copy(error = REVOKE_ERROR) }
        }
    }

    private fun InviteDraft.toInput() = CreateInvite(
        email = email.trim().ifBlank { null },
        note = note.trim().ifBlank { null },
        maxUses = maxUses.toIntOrNull(),
        expiresInDays = expiresInDays.toIntOrNull(),
    )

    private companion object {
        const val LOAD_ERROR = "Couldn't load your invites. Try again."
        const val CREATE_ERROR = "Couldn't create the invite. Check the fields and try again."
        const val REVOKE_ERROR = "Couldn't revoke that invite. Try again."
    }
}
